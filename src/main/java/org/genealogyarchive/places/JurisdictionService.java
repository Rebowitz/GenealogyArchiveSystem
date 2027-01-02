package org.genealogyarchive.places;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.JurisdictionLinkRepository;
import org.genealogyarchive.data.JurisdictionLinkRepository.LinkFields;
import org.genealogyarchive.data.JurisdictionLinkRepository.StoredLink;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.people.Dates;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.people.ProvenanceView;
import org.genealogyarchive.people.Provenances;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Which Place lay within which, in what respect, on what basis and when (BUILD-SPEC s.13; L-002, A-010; D4-18, D4-30). One
 * entry makes one link and nothing else. A change of county is another link; both Places stay who they are. Overlapping,
 * disputed and contradictory links stand side by side, and no link is chosen as the right one. A link entered by mistake is
 * withdrawn, which is final.
 *
 * <p>Locks (W13): the Record named as provenance, both Places FOR SHARE in UUID order, then the link's own row.
 */
public final class JurisdictionService {

    private static final String LINK = "The jurisdiction link";

    /** What can be corrected. Without a basis it is UNKNOWN. */
    public record Details(JurisdictionKind kind, JurisdictionBasis basis, String validFrom, String validTo,
                          ProvenanceInput provenance) {

        public static Details of(JurisdictionKind kind) {
            return new Details(kind, null, null, null, ProvenanceInput.NONE);
        }
    }

    /** Which date of a link. */
    public enum LinkDate { VALID_FROM, VALID_TO }

    /** A link seen from one of its Places. */
    public record LinkView(JurisdictionLink link, Place other, ProvenanceView provenance) {
    }

    /** {@code within}: what the Place lies within. {@code contains}: what lies within the Place. */
    public record LinksView(List<LinkView> within, List<LinkView> contains) {
    }

    private final PlaceContext ctx;
    private final Dates dates;
    private final Provenances provenances;

    JurisdictionService(PlaceContext ctx) {
        this.ctx = ctx;
        this.dates = new Dates(ctx.dates(), ctx.clock());
        this.provenances = new Provenances(ctx.records());
    }

    // ---- reading ---------------------------------------------------------------------------------

    /** All links of a Place, withdrawn ones included, in the order of their confirmed dates. */
    public LinksView ofPlace(Actor actor, UUID placeId) {
        requirePlace(actor, placeId);
        return new LinksView(views(actor, placeId, ctx.links().ofPlaces(List.of(placeId))),
                views(actor, placeId, ctx.links().within(placeId)));
    }

    private List<LinkView> views(Actor actor, UUID placeId, List<StoredLink> links) {
        Set<UUID> others = new HashSet<>();
        links.forEach(s -> others.add(s.link().other(placeId)));
        Map<UUID, Place> places = ctx.places().findAll(others);
        return links.stream().sorted(Comparator.comparing(StoredLink::link, BY_DATE)).map(s -> new LinkView(s.link(),
                places.get(s.link().other(placeId)), provenances.view(actor, s.provenance()))).toList();
    }

    /** By the first day of the start, or without one by that of the end; links without a confirmed date last, as entered. */
    private static final Comparator<JurisdictionLink> BY_DATE = Comparator
            .comparing(JurisdictionService::firstDay, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(l -> earliest(l.validFrom()) != null);

    private static Long firstDay(JurisdictionLink l) {
        Long from = earliest(l.validFrom());
        return from != null ? from : earliest(l.validTo());
    }

    private static Long earliest(StoredHistoricalDate d) {
        return d == null ? null : d.envelope().earliestJdn();
    }

    public JurisdictionLink get(Actor actor, UUID linkId) {
        return stored(actor, linkId).link();
    }

    /** With the stored references, which do not leave this class. */
    private StoredLink stored(Actor actor, UUID linkId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        return ctx.links().find(linkId).orElseThrow(() -> new NotFoundException(LINK));
    }

    public List<ChangeRecord> history(Actor actor, UUID linkId, HistoryService history) {
        get(actor, linkId);
        return history.forObject(actor, JurisdictionLinkRepository.OBJECT_TYPE, linkId);
    }

    /**
     * The ways on which the Place would lie within itself at one time. They are for the researcher's attention: read from the
     * links as they stand, never stored, and never a reason to refuse one (D4-18, clarifications s.1.4).
     */
    public JurisdictionCycles cycles(Actor actor, UUID placeId) {
        requirePlace(actor, placeId);
        List<List<JurisdictionLink>> found = new ArrayList<>();
        boolean complete = JurisdictionCycles.search(placeId, ctx.links().upwardsFrom(placeId), found);
        Set<UUID> ids = new HashSet<>();
        found.forEach(c -> c.forEach(l -> ids.add(l.placeId())));
        Map<UUID, Place> places = ctx.places().findAll(ids);
        return new JurisdictionCycles(found.stream().map(c -> new JurisdictionCycles.Cycle(c.stream()
                .map(l -> new JurisdictionCycles.Step(l, places.get(l.placeId()), places.get(l.jurisdictionPlaceId()))).toList()))
                .toList(), complete);
    }

    // ---- writing ---------------------------------------------------------------------------------

    /** {@code placeId} lies within {@code jurisdictionPlaceId}. */
    public JurisdictionLink create(Actor actor, UUID placeId, UUID jurisdictionPlaceId, Details details) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        if (placeId.equals(jurisdictionPlaceId)) {
            requirePlace(actor, placeId);
            throw new RuleViolationException("A Place does not lie within itself.");
        }
        return ctx.tx().execute(s -> {
            requireKind(details);
            Provenance provenance = provenances.resolve(actor, details.provenance(), Provenance.NONE);
            Map<UUID, Place> places = lockBoth(placeId, jurisdictionPlaceId);
            places.values().forEach(PlaceService::requireActive);
            String from = Dates.expression(details.validFrom(), "The first date");
            String to = Dates.expression(details.validTo(), "The last date");
            UUID id = GlobalIds.newId();
            ctx.links().insert(id, placeId, jurisdictionPlaceId, new LinkFields(details.kind(), basis(details),
                    dates.create(actor, from), dates.create(actor, to), provenance), ctx.clock().instant(), actor.userId());
            List<FieldChange> changes = new ArrayList<>(List.of(
                    FieldChange.set("place", FieldClass.IMMUTABLE, places.get(placeId).friendlyId()),
                    FieldChange.set("lies_within", FieldClass.IMMUTABLE, places.get(jurisdictionPlaceId).friendlyId()),
                    FieldChange.set("jurisdiction_kind", FieldClass.INTERPRETIVE, details.kind()),
                    FieldChange.set("basis", FieldClass.INTERPRETIVE, basis(details)),
                    FieldChange.set("valid_from", FieldClass.CORRECTABLE, from),
                    FieldChange.set("valid_to", FieldClass.CORRECTABLE, to)));
            provenances.changes(changes, Provenance.NONE, provenance);
            ctx.recorder().record(actor, JurisdictionLinkRepository.OBJECT_TYPE, id, ChangeKinds.CREATED, changes, null);
            return ctx.links().find(id).orElseThrow().link();
        });
    }

    public JurisdictionLink correct(Actor actor, UUID linkId, long expectedVersion, Details details, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            requireKind(details);
            StoredLink before = stored(actor, linkId);
            Provenance provenance = provenances.correct(actor, details.provenance(), before.provenance());
            StoredLink stored = lockCurrent(before.link(), expectedVersion);
            JurisdictionLink l = stored.link();
            if (before.link().version() != l.version()) {
                throw new ConflictException(LINK); // what was withheld was judged on an earlier state
            }
            String from = Dates.expression(details.validFrom(), "The first date");
            String to = Dates.expression(details.validTo(), "The last date");
            List<FieldChange> changes = new ArrayList<>(List.of(
                    FieldChange.of("jurisdiction_kind", FieldClass.INTERPRETIVE, l.kind(), details.kind()),
                    FieldChange.of("basis", FieldClass.INTERPRETIVE, l.basis(), basis(details))));
            Dates.changes(changes, "valid_from", l.validFrom(), from);
            Dates.changes(changes, "valid_to", l.validTo(), to);
            provenances.changes(changes, stored.provenance(), provenance);
            if (changes.stream().noneMatch(FieldChange::changed)) {
                return l;
            }
            update(l, new LinkFields(details.kind(), basis(details), dates.correct(actor, l.validFrom(), from),
                    dates.correct(actor, l.validTo(), to), provenance));
            return recorded(actor, l, ChangeKinds.CORRECTED, changes, reason);
        });
    }

    /** Confirms an interpretation of one of the link's dates, or clears it when {@code reading} is null (HD-7). */
    public JurisdictionLink interpretDate(Actor actor, UUID linkId, long expectedVersion, LinkDate which,
                                          DateInterpretation reading, InterpretationOrigin origin) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            StoredLink stored = lockCurrent(get(actor, linkId), expectedVersion);
            JurisdictionLink l = stored.link();
            StoredHistoricalDate d = which == LinkDate.VALID_FROM ? l.validFrom() : l.validTo();
            if (d == null) {
                throw new NotFoundException("The date");
            }
            FieldChange change = dates.interpret(actor, d, reading, origin, which == LinkDate.VALID_FROM ? "valid_from" : "valid_to");
            update(l, new LinkFields(l.kind(), l.basis(), PlaceService.id(l.validFrom()), PlaceService.id(l.validTo()), stored.provenance()));
            return recorded(actor, l, ChangeKinds.INTERPRETED, List.of(change), null);
        });
    }

    /** Final. The link stays visible as withdrawn, with who withdrew it and why. */
    public JurisdictionLink withdraw(Actor actor, UUID linkId, long expectedVersion, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            JurisdictionLink l = lockCurrent(get(actor, linkId), expectedVersion).link();
            if (!ctx.links().withdraw(linkId, expectedVersion, ctx.clock().instant(), actor.userId())) {
                throw new ConflictException(LINK);
            }
            return recorded(actor, l, ChangeKinds.WITHDRAWN, List.of(FieldChange.of("lifecycle", FieldClass.CORRECTABLE,
                    LinkLifecycle.ACTIVE, LinkLifecycle.WITHDRAWN)), reason);
        });
    }

    private Map<UUID, Place> lockBoth(UUID a, UUID b) {
        Map<UUID, Place> locked = new HashMap<>();
        for (UUID id : LockSequence.ordered(List.of(a, b))) {
            locked.put(id, ctx.places().lockShared(id).orElseThrow(() -> new NotFoundException(PlaceService.PLACE)));
        }
        return locked;
    }

    /** Locks both Places and reads the link again: it can have changed while they were waited for. */
    private StoredLink lockCurrent(JurisdictionLink l, long expectedVersion) {
        lockBoth(l.placeId(), l.jurisdictionPlaceId());
        StoredLink now = ctx.links().find(l.linkId()).orElseThrow();
        if (now.link().version() != expectedVersion) {
            throw new ConflictException(LINK);
        }
        if (now.link().withdrawn()) {
            throw new RuleViolationException("The jurisdiction link is withdrawn and no longer changes. Enter the right one as a new link.");
        }
        return now;
    }

    private void update(JurisdictionLink l, LinkFields f) {
        if (!ctx.links().update(l.linkId(), l.version(), f)) {
            throw new ConflictException(LINK);
        }
    }

    private JurisdictionLink recorded(Actor actor, JurisdictionLink l, String kind, List<FieldChange> changes, String reason) {
        ctx.recorder().record(actor, JurisdictionLinkRepository.OBJECT_TYPE, l.linkId(), kind, changes, reason);
        return ctx.links().find(l.linkId()).orElseThrow().link();
    }

    private void requirePlace(Actor actor, UUID placeId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        ctx.places().find(placeId).orElseThrow(() -> new NotFoundException(PlaceService.PLACE));
    }

    private static void requireKind(Details d) {
        if (d.kind() == null) {
            throw new RuleViolationException("The kind of jurisdiction is needed.");
        }
    }

    private static JurisdictionBasis basis(Details d) {
        return d.basis() == null ? JurisdictionBasis.UNKNOWN : d.basis();
    }
}
