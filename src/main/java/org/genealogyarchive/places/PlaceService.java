package org.genealogyarchive.places;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.JurisdictionLinkRepository.StoredLink;
import org.genealogyarchive.data.PlaceRepository;
import org.genealogyarchive.data.PlaceRepository.NameFields;
import org.genealogyarchive.data.PlaceRepository.PlaceFields;
import org.genealogyarchive.data.PlaceRepository.StoredName;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.identity.FriendlyId;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.people.Dates;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.people.ProvenanceView;
import org.genealogyarchive.people.Provenances;
import org.genealogyarchive.records.RecordAccess;
import org.genealogyarchive.records.Texts;
import org.genealogyarchive.records.Vocabulary;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Places and their Names (BUILD-SPEC s.11, s.13; A-001 to A-003, L-001; D4-02, D4-03, D4-18, D4-20, D4-21). A Place is its
 * identity: a rename, another type, location or jurisdiction changes what is known about it, never which Place it is, and
 * makes no other Place. Notes are kept as written and never converted into anything (D4-30). Changes are recorded in the
 * Place's Change History in the same transaction.
 *
 * <p>Places have no restriction (D4-16). What can be confidential about them is where something was found: a restricted
 * Record or its Citation is absent for those who may not see it, and they cannot replace it. The stored references leave this
 * class only as a {@link ProvenanceView}.
 *
 * <p>Locks (W13, as W8 and W9 for Persons): the Record named as provenance, then the Place: FOR UPDATE when its own row can
 * change, otherwise FOR SHARE.
 */
public final class PlaceService {

    static final String PLACE = "The Place";
    private static final String NAME = "The Name";
    private static final Pattern DEGREES = Pattern.compile("[+-]?\\d{1,3}(\\.\\d{1,8})?");

    /** What is known about a Place, as entered; every value is optional. Coordinates are decimal degrees, both or neither. */
    public record PlaceInput(String typeCode, String approximateLocation, String latitude, String longitude,
                             String precisionNote, String note) {

        public static final PlaceInput NONE = new PlaceInput(null, null, null, null, null, null);

        public static PlaceInput ofType(String typeCode) {
            return new PlaceInput(typeCode, null, null, null, null, null);
        }
    }

    /** Names as entered. Only the Name as written is needed. */
    public record NameInput(String nameAsWritten, String nameType, String validFrom, String validTo, ProvenanceInput provenance) {

        public static NameInput of(String nameAsWritten, String nameType) {
            return new NameInput(nameAsWritten, nameType, null, null, ProvenanceInput.NONE);
        }
    }

    /** One line of the list. {@code within} names the Places it is linked to, at any time and on any basis. */
    public record PlaceSummary(Place place, String typeLabel, List<String> otherNames, List<String> within) {
    }

    public record NameView(PlaceName name, boolean preferred, String typeLabel, ProvenanceView provenance) {
    }

    /** Which date of a Name. */
    public enum NameDate { VALID_FROM, VALID_TO }

    private final PlaceContext ctx;
    private final Dates dates;
    private final Provenances provenances;
    private final PlaceTypeService types;

    PlaceService(PlaceContext ctx) {
        this.ctx = ctx;
        this.dates = new Dates(ctx.dates(), ctx.clock());
        this.provenances = new Provenances(ctx.records());
        this.types = new PlaceTypeService(ctx);
    }

    // ---- reading ---------------------------------------------------------------------------------

    public Place get(Actor actor, UUID placeId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        return ctx.places().find(placeId).orElseThrow(() -> new NotFoundException(PLACE));
    }

    /** Resolves "PL00010", in any case and with any number of leading zeros. */
    public Place getByFriendlyId(Actor actor, String text) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        OptionalLong number = RecordAccess.friendlyNumber(text, PlaceRepository.PREFIX);
        return (number.isEmpty() ? Optional.<Place>empty() : ctx.places().findByNumber(number.getAsLong()))
                .orElseThrow(() -> new NotFoundException(PLACE));
    }

    /**
     * Places with {@code name} anywhere in a documented Name, or all of them, in alphabetical order. This helps to find
     * Places and says nothing about which Place a source means (D4-21, SR-008).
     *
     * @param category only Places whose type has it; null for all, those without a type included
     */
    public List<PlaceSummary> list(Actor actor, String name, PlaceType.Category category, boolean includeDeleted, int limit) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        boolean deleted = includeDeleted && AccessPolicy.allows(actor, Permission.EDIT_RECORDS);
        List<Place> found = ctx.places().list(Texts.optional(name, "The Name to find", 500), category, deleted,
                Math.max(1, Math.min(limit, 500)));
        List<UUID> ids = found.stream().map(Place::placeId).toList();
        Map<UUID, List<PlaceName>> names = ctx.places().names(ids, false).stream().map(StoredName::name)
                .collect(Collectors.groupingBy(PlaceName::placeId));
        Map<UUID, List<JurisdictionLink>> links = ctx.links().ofPlaces(ids).stream().map(StoredLink::link).filter(l -> !l.withdrawn())
                .collect(Collectors.groupingBy(JurisdictionLink::placeId));
        Set<UUID> jurisdictions = new HashSet<>();
        links.values().forEach(x -> x.forEach(l -> jurisdictions.add(l.jurisdictionPlaceId())));
        Map<UUID, Place> within = ctx.places().findAll(jurisdictions);
        Map<String, String> labels = ctx.places().types().stream().collect(Collectors.toMap(PlaceType::code, PlaceType::label));
        return found.stream().map(p -> new PlaceSummary(p, p.typeCode() == null ? null : labels.get(p.typeCode()),
                names.getOrDefault(p.placeId(), List.of()).stream().map(PlaceName::nameAsWritten)
                        .filter(n -> !n.equals(p.displayName())).distinct().toList(),
                links.getOrDefault(p.placeId(), List.of()).stream().map(l -> within.get(l.jurisdictionPlaceId()).label())
                        .distinct().toList())).toList();
    }

    /** A Place's Names in the order they were entered; deleted ones only for those who can restore them. */
    public List<NameView> names(Actor actor, UUID placeId) {
        Place place = get(actor, placeId);
        Map<String, String> labels = ctx.vocabularies().labels(actor, Vocabulary.PLACE_NAME_TYPE);
        return ctx.places().names(List.of(placeId), AccessPolicy.allows(actor, Permission.EDIT_RECORDS)).stream()
                .map(s -> new NameView(s.name(), s.name().placeNameId().equals(place.displayNameId()),
                        s.name().nameType() == null ? null : labels.get(s.name().nameType()), provenances.view(actor, s.provenance())))
                .toList();
    }

    public List<ChangeRecord> history(Actor actor, UUID placeId, HistoryService history) {
        get(actor, placeId);
        return history.forObject(actor, PlaceRepository.OBJECT_TYPE, placeId);
    }

    // ---- Places ----------------------------------------------------------------------------------

    /** @param name the first, and then preferred, Name; null for a Place whose Name is not known */
    public Place create(Actor actor, PlaceInput input, NameInput name) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            PlaceFields f = checked(input, null);
            NameFields fields = name == null ? null : checked(actor, name, null);
            UUID id = GlobalIds.newId();
            FriendlyId friendlyId = ctx.friendlyIds().allocate(PlaceRepository.OBJECT_TYPE);
            ctx.places().insert(id, friendlyId.number(), f, ctx.clock().instant(), actor.userId());
            List<FieldChange> changes = new ArrayList<>();
            changes.add(FieldChange.set("friendly_id", FieldClass.IMMUTABLE, friendlyId.value()));
            changes.addAll(changes(new PlaceFields(null, null, null, null, null, null), f));
            ctx.recorder().record(actor, PlaceRepository.OBJECT_TYPE, id, ChangeKinds.CREATED, changes, null);
            if (name != null) {
                UUID nameId = insertName(actor, id, name, fields, 1, "(preferred)");
                ctx.places().setFirstPreferredName(id, nameId);
            }
            return ctx.places().find(id).orElseThrow();
        });
    }

    public Place correct(Actor actor, UUID placeId, long expectedVersion, PlaceInput input, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            Place p = lockForUpdate(placeId, expectedVersion);
            PlaceFields f = checked(input, p.typeCode());
            return update(actor, p, p.displayNameId(), f, changes(fields(p), f), reason);
        });
    }

    /** Chooses which Name is shown; every other Name stays (L-001). Null for none. */
    public Place prefer(Actor actor, UUID placeId, long expectedVersion, UUID nameId, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            Place p = lockForUpdate(placeId, expectedVersion);
            PlaceName name = nameId == null ? null : name(placeId, nameId);
            if (name != null && name.deleted()) {
                throw new RuleViolationException("The Name is deleted.");
            }
            return update(actor, p, nameId, fields(p), List.of(preferredChange(p, nameId)), reason);
        });
    }

    /** The wording for the reader of the history. Which Name is preferred is decided by its row, in {@link #update}. */
    private FieldChange preferredChange(Place p, UUID nameId) {
        List<PlaceName> all = ctx.places().names(List.of(p.placeId()), true).stream().map(StoredName::name).toList();
        return FieldChange.of("preferred_name", FieldClass.CORRECTABLE, described(all, p.displayNameId()), described(all, nameId));
    }

    /** The Name as written, and which row it is if the Place has another Name with the same wording. */
    private static String described(List<PlaceName> all, UUID nameId) {
        if (nameId == null) {
            return null;
        }
        PlaceName name = all.stream().filter(n -> n.placeNameId().equals(nameId)).findFirst().orElseThrow();
        boolean alone = all.stream().filter(n -> n.nameAsWritten().equals(name.nameAsWritten())).count() == 1;
        return name.nameAsWritten() + (alone ? "" : " (" + name.rowLabel() + ")");
    }

    private Place update(Actor actor, Place p, UUID displayNameId, PlaceFields f, List<FieldChange> changes, String reason) {
        if (Objects.equals(displayNameId, p.displayNameId()) && changes.stream().noneMatch(FieldChange::changed)) {
            return p;
        }
        if (!ctx.places().update(p.placeId(), p.version(), displayNameId, f)) {
            throw new ConflictException(PLACE);
        }
        ctx.recorder().record(actor, PlaceRepository.OBJECT_TYPE, p.placeId(), ChangeKinds.CORRECTED, changes, reason);
        return ctx.places().find(p.placeId()).orElseThrow();
    }

    /** Recoverable. Names and jurisdiction links stay as they are. */
    public Place delete(Actor actor, UUID placeId, long expectedVersion, String reason) {
        return lifecycle(actor, placeId, expectedVersion, PlaceLifecycle.DELETED, ChangeKinds.DELETED, reason);
    }

    public Place restore(Actor actor, UUID placeId, long expectedVersion, String reason) {
        return lifecycle(actor, placeId, expectedVersion, PlaceLifecycle.ACTIVE, ChangeKinds.RESTORED, reason);
    }

    private Place lifecycle(Actor actor, UUID placeId, long expectedVersion, PlaceLifecycle to, String kind, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            Place p = ctx.places().lock(placeId).orElseThrow(() -> new NotFoundException(PLACE));
            requireVersion(p, expectedVersion);
            if (p.lifecycle() == to) {
                throw new RuleViolationException("The Place is " + to.name().toLowerCase(Locale.ROOT) + ".");
            }
            boolean deleting = to == PlaceLifecycle.DELETED;
            if (!ctx.places().updateLifecycle(placeId, expectedVersion, to, deleting ? ctx.clock().instant() : null,
                    deleting ? actor.userId() : null)) {
                throw new ConflictException(PLACE);
            }
            ctx.recorder().record(actor, PlaceRepository.OBJECT_TYPE, placeId, kind,
                    List.of(FieldChange.of("lifecycle", FieldClass.CORRECTABLE, p.lifecycle(), to)), reason);
            return ctx.places().find(placeId).orElseThrow();
        });
    }

    private Place lockForUpdate(UUID placeId, long expectedVersion) {
        Place p = ctx.places().lock(placeId).orElseThrow(() -> new NotFoundException(PLACE));
        requireVersion(p, expectedVersion);
        requireActive(p);
        return p;
    }

    private void lockSharedActive(UUID placeId) {
        requireActive(ctx.places().lockShared(placeId).orElseThrow(() -> new NotFoundException(PLACE)));
    }

    private static void requireVersion(Place p, long expectedVersion) {
        if (p.version() != expectedVersion) {
            throw new ConflictException(PLACE);
        }
    }

    static void requireActive(Place p) {
        if (p.deleted()) {
            throw new RuleViolationException("The Place " + p.friendlyId() + " is deleted. Restore it first.");
        }
    }

    private static List<FieldChange> changes(PlaceFields from, PlaceFields to) {
        return List.of(FieldChange.of("place_type", FieldClass.CORRECTABLE, from.typeCode(), to.typeCode()),
                FieldChange.of("approximate_location", FieldClass.CORRECTABLE, from.approximateLocation(), to.approximateLocation()),
                FieldChange.of("latitude", FieldClass.CORRECTABLE, plain(from.latitude()), plain(to.latitude())),
                FieldChange.of("longitude", FieldClass.CORRECTABLE, plain(from.longitude()), plain(to.longitude())),
                FieldChange.of("precision_note", FieldClass.CORRECTABLE, from.precisionNote(), to.precisionNote()),
                FieldChange.of("note", FieldClass.CORRECTABLE, from.note(), to.note()));
    }

    private static String plain(BigDecimal d) {
        return d == null ? null : d.toPlainString();
    }

    private static PlaceFields fields(Place p) {
        return new PlaceFields(p.typeCode(), p.approximateLocation(), p.latitude(), p.longitude(), p.precisionNote(), p.note());
    }

    private PlaceFields checked(PlaceInput i, String currentType) {
        BigDecimal latitude = degrees(i.latitude(), "The latitude", 90);
        BigDecimal longitude = degrees(i.longitude(), "The longitude", 180);
        if ((latitude == null) != (longitude == null)) {
            throw new RuleViolationException("Latitude and longitude are entered together.");
        }
        String precision = Texts.optional(i.precisionNote(), "The note on precision", 500);
        if (precision != null && latitude == null) {
            throw new RuleViolationException("The note on precision belongs to a latitude and longitude. Describe the location in words instead.");
        }
        return new PlaceFields(types.requireUsable(i.typeCode(), currentType),
                Texts.optional(i.approximateLocation(), "The approximate location", 1000, true), latitude, longitude, precision,
                Texts.optional(i.note(), "The note", 8000, true));
    }

    /** Decimal degrees with the digits as entered: 39.10 stays 39.10, and nothing is added to 39.1. */
    private static BigDecimal degrees(String text, String what, int limit) {
        String t = text == null ? "" : text.strip();
        if (t.isEmpty()) {
            return null;
        }
        if (!DEGREES.matcher(t).matches() || new BigDecimal(t).abs().compareTo(BigDecimal.valueOf(limit)) > 0) {
            throw new RuleViolationException(what + " is a number of degrees from -" + limit + " to " + limit
                    + " with at most 8 decimals, such as 39.1. South and west are negative.");
        }
        return new BigDecimal(t);
    }

    // ---- Names -----------------------------------------------------------------------------------

    /** Adds a Name beside those already there (L-001, A-010). */
    public PlaceName addName(Actor actor, UUID placeId, NameInput input) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            NameFields fields = checked(actor, input, null);
            lockSharedActive(placeId);
            return ctx.places().name(insertName(actor, placeId, input, fields, ctx.places().nextNameSequence(placeId), null))
                    .orElseThrow().name();
        });
    }

    public PlaceName correctName(Actor actor, UUID placeId, UUID nameId, long expectedVersion, NameInput input, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            // The Name is read before its Place is locked, because the provenance is locked before both. The versions decide.
            StoredName stored = stored(placeId, nameId);
            PlaceName n = stored.name();
            NameFields f = checked(actor, input, stored);
            lockSharedActive(placeId);
            requireCurrent(n, expectedVersion);
            String from = Dates.expression(input.validFrom(), "The first date");
            String to = Dates.expression(input.validTo(), "The last date");
            List<FieldChange> changes = new ArrayList<>(List.of(
                    FieldChange.of("name_as_written", FieldClass.CORRECTABLE, n.nameAsWritten(), f.nameAsWritten()),
                    FieldChange.of("name_type", FieldClass.CORRECTABLE, n.nameType(), f.nameType())));
            Dates.changes(changes, "valid_from", n.validFrom(), from);
            Dates.changes(changes, "valid_to", n.validTo(), to);
            provenances.changes(changes, stored.provenance(), f.provenance());
            if (changes.stream().noneMatch(FieldChange::changed)) {
                return n;
            }
            updateName(n, withDates(f, dates.correct(actor, n.validFrom(), from), dates.correct(actor, n.validTo(), to)));
            return recorded(actor, n, ChangeKinds.CORRECTED, changes, reason);
        });
    }

    /** Confirms an interpretation of one of the Name's dates, or clears it when {@code reading} is null (HD-7). */
    public PlaceName interpretNameDate(Actor actor, UUID placeId, UUID nameId, long expectedVersion, NameDate which,
                                       DateInterpretation reading, InterpretationOrigin origin) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            lockSharedActive(placeId);
            StoredName stored = stored(placeId, nameId);
            PlaceName n = stored.name();
            requireCurrent(n, expectedVersion);
            StoredHistoricalDate d = which == NameDate.VALID_FROM ? n.validFrom() : n.validTo();
            if (d == null) {
                throw new NotFoundException("The date");
            }
            FieldChange change = dates.interpret(actor, d, reading, origin, which == NameDate.VALID_FROM ? "valid_from" : "valid_to");
            updateName(n, new NameFields(n.nameAsWritten(), n.nameType(), id(n.validFrom()), id(n.validTo()), stored.provenance()));
            return recorded(actor, n, ChangeKinds.INTERPRETED, List.of(change), null);
        });
    }

    /** Recoverable. A deleted Name is no longer the preferred one; another is not chosen. */
    public PlaceName deleteName(Actor actor, UUID placeId, UUID nameId, long expectedVersion, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            Place p = ctx.places().lock(placeId).orElseThrow(() -> new NotFoundException(PLACE));
            requireActive(p);
            PlaceName n = name(placeId, nameId);
            requireCurrent(n, expectedVersion);
            if (nameId.equals(p.displayNameId())) {
                update(actor, p, null, fields(p), List.of(preferredChange(p, null)), reason);
            }
            return nameLifecycle(actor, n, PlaceLifecycle.DELETED, ChangeKinds.DELETED, reason);
        });
    }

    public PlaceName restoreName(Actor actor, UUID placeId, UUID nameId, long expectedVersion, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            lockSharedActive(placeId);
            PlaceName n = name(placeId, nameId);
            if (n.version() != expectedVersion) {
                throw new ConflictException(NAME);
            }
            if (!n.deleted()) {
                throw new RuleViolationException("The Name is not deleted.");
            }
            return nameLifecycle(actor, n, PlaceLifecycle.ACTIVE, ChangeKinds.RESTORED, reason);
        });
    }

    private PlaceName nameLifecycle(Actor actor, PlaceName n, PlaceLifecycle to, String kind, String reason) {
        boolean deleting = to == PlaceLifecycle.DELETED;
        if (!ctx.places().updateNameLifecycle(n.placeNameId(), n.version(), to, deleting ? ctx.clock().instant() : null,
                deleting ? actor.userId() : null)) {
            throw new ConflictException(NAME);
        }
        return recorded(actor, n, kind, List.of(FieldChange.of("lifecycle", FieldClass.CORRECTABLE, n.lifecycle(), to)), reason);
    }

    private UUID insertName(Actor actor, UUID placeId, NameInput input, NameFields f, int sequence, String mark) {
        UUID id = GlobalIds.newId();
        String from = Dates.expression(input.validFrom(), "The first date");
        String to = Dates.expression(input.validTo(), "The last date");
        ctx.places().insertName(id, placeId, withDates(f, dates.create(actor, from), dates.create(actor, to)), sequence,
                ctx.clock().instant(), actor.userId());
        List<FieldChange> changes = new ArrayList<>(List.of(
                FieldChange.set("name_as_written", FieldClass.CORRECTABLE, f.nameAsWritten()),
                FieldChange.set("name_type", FieldClass.CORRECTABLE, f.nameType()),
                FieldChange.set("valid_from", FieldClass.CORRECTABLE, from),
                FieldChange.set("valid_to", FieldClass.CORRECTABLE, to)));
        provenances.changes(changes, Provenance.NONE, f.provenance());
        ctx.recorder().record(actor, PlaceRepository.OBJECT_TYPE, placeId, ChangeKinds.CREATED, changes,
                PlaceName.rowLabel(id, sequence) + (mark == null ? "" : " " + mark));
        return id;
    }

    private PlaceName recorded(Actor actor, PlaceName n, String kind, List<FieldChange> changes, String reason) {
        ctx.recorder().record(actor, PlaceRepository.OBJECT_TYPE, n.placeId(), kind, changes,
                n.rowLabel() + (reason == null || reason.isBlank() ? "" : ": " + reason.strip()));
        return ctx.places().name(n.placeNameId()).orElseThrow().name();
    }

    private void updateName(PlaceName n, NameFields f) {
        if (!ctx.places().updateName(n.placeNameId(), n.version(), f)) {
            throw new ConflictException(NAME);
        }
    }

    private PlaceName name(UUID placeId, UUID nameId) {
        return stored(placeId, nameId).name();
    }

    private StoredName stored(UUID placeId, UUID nameId) {
        return ctx.places().name(nameId).filter(s -> s.name().placeId().equals(placeId))
                .orElseThrow(() -> new NotFoundException(NAME));
    }

    private static void requireCurrent(PlaceName n, long expectedVersion) {
        if (n.version() != expectedVersion) {
            throw new ConflictException(NAME);
        }
        if (n.deleted()) {
            throw new RuleViolationException("The Name is deleted. Restore it first.");
        }
    }

    /** Checks the input and resolves (and locks) its provenance. The dates are left open. */
    private NameFields checked(Actor actor, NameInput i, StoredName current) {
        return new NameFields(Texts.required(i.nameAsWritten(), "The Name as written", 500),
                ctx.vocabularies().requireUsable(Vocabulary.PLACE_NAME_TYPE, i.nameType(), current == null ? null : current.name().nameType()),
                null, null, current == null ? provenances.resolve(actor, i.provenance(), Provenance.NONE)
                        : provenances.correct(actor, i.provenance(), current.provenance()));
    }

    private static NameFields withDates(NameFields f, UUID from, UUID to) {
        return new NameFields(f.nameAsWritten(), f.nameType(), from, to, f.provenance());
    }

    static UUID id(StoredHistoricalDate d) {
        return d == null ? null : d.id();
    }
}
