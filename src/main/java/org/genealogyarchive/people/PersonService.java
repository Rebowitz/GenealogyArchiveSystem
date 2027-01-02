package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.PersonRepository;
import org.genealogyarchive.data.PersonRepository.NameFields;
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
import org.genealogyarchive.records.RecordAccess;
import org.genealogyarchive.records.Texts;
import org.genealogyarchive.records.Vocabulary;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Persons and their Names (BUILD-SPEC s.8, s.11; A-001 to A-003, P-001; D4-02, D4-03, D4-10, D4-17, D4-21). A Person is its
 * identity: every other value can be unknown, and can change without changing who it is. Changes are recorded in the
 * Person's Change History in the same transaction.
 *
 * <p>Locks: the Record named as provenance, then the Person: FOR UPDATE when its own row can change, otherwise FOR SHARE
 * (W8, W9).
 */
public final class PersonService {

    private static final String NAME = "The Name";

    /** Names as entered. Only the Name as written is needed. */
    public record NameInput(String nameAsWritten, String given, String surname, String prefix, String suffix,
                            String nameType, String validFrom, String validTo, ProvenanceInput provenance) {

        public static NameInput of(String nameAsWritten, String nameType) {
            return new NameInput(nameAsWritten, null, null, null, null, nameType, null, null, ProvenanceInput.NONE);
        }
    }

    /** One line of the list: the Person and the other documented Names. */
    public record PersonSummary(Person person, List<String> otherNames) {
    }

    public record NameView(PersonName name, boolean preferred, String typeLabel, ProvenanceView provenance) {
    }

    /** Which date of a Name. */
    public enum NameDate { VALID_FROM, VALID_TO }

    private final PeopleContext ctx;
    private final Dates dates;
    private final Provenances provenances;

    PersonService(PeopleContext ctx) {
        this.ctx = ctx;
        this.dates = new Dates(ctx.dates(), ctx.clock());
        this.provenances = new Provenances(ctx.records());
    }

    // ---- reading ---------------------------------------------------------------------------------

    public Person get(Actor actor, UUID personId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        return ctx.persons().find(personId).filter(p -> PeopleAccess.canSee(actor, p))
                .orElseThrow(() -> new NotFoundException(PeopleAccess.PERSON));
    }

    /** Resolves "P00127", in any case and with any number of leading zeros. */
    public Person getByFriendlyId(Actor actor, String text) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        OptionalLong number = RecordAccess.friendlyNumber(text, PersonRepository.PREFIX);
        return (number.isEmpty() ? java.util.Optional.<Person>empty() : ctx.persons().findByNumber(number.getAsLong()))
                .filter(p -> PeopleAccess.canSee(actor, p)).orElseThrow(() -> new NotFoundException(PeopleAccess.PERSON));
    }

    /**
     * Persons with {@code name} anywhere in a documented Name, or all of them, in alphabetical order. This helps to find
     * Persons and says nothing about who they are (D4-21, SR-008).
     */
    public List<PersonSummary> list(Actor actor, String name, boolean includeDeleted, int limit) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        boolean deleted = includeDeleted && AccessPolicy.allows(actor, Permission.EDIT_RECORDS);
        List<Person> found = ctx.persons().list(Texts.optional(name, "The Name to find", 500), deleted,
                PeopleAccess.seesRestrictedPeople(actor), Math.max(1, Math.min(limit, 500)));
        Map<UUID, List<PersonName>> names = ctx.persons().names(found.stream().map(Person::personId).toList(), false).stream()
                .collect(Collectors.groupingBy(PersonName::personId));
        return found.stream().map(p -> new PersonSummary(p, names.getOrDefault(p.personId(), List.of()).stream()
                .map(PersonName::nameAsWritten).filter(n -> !n.equals(p.displayName())).distinct().toList())).toList();
    }

    /** A Person's Names in the order they were entered; deleted ones only for those who can restore them. */
    public List<NameView> names(Actor actor, UUID personId) {
        Person person = get(actor, personId);
        Map<String, String> labels = ctx.vocabularies().labels(actor, Vocabulary.PERSON_NAME_TYPE);
        return ctx.persons().names(List.of(personId), AccessPolicy.allows(actor, Permission.EDIT_RECORDS)).stream()
                .map(n -> new NameView(n, n.personNameId().equals(person.displayNameId()),
                        n.nameType() == null ? null : labels.get(n.nameType()), provenances.view(actor, n.provenance()))).toList();
    }

    public List<ChangeRecord> history(Actor actor, UUID personId, HistoryService history) {
        get(actor, personId);
        return history.forObject(actor, PersonRepository.OBJECT_TYPE, personId);
    }

    // ---- Persons ---------------------------------------------------------------------------------

    /** @param name the first, and then preferred, Name; null for a Person whose Name is not known (A-003) */
    public Person create(Actor actor, LivingStatus living, String note, NameInput name) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        LivingStatus status = living == null ? LivingStatus.UNKNOWN : living;
        String n = Texts.optional(note, "The note", 8000, true);
        return ctx.tx().execute(s -> {
            NameFields fields = name == null ? null : checked(actor, name, null);
            UUID id = GlobalIds.newId();
            FriendlyId friendlyId = ctx.friendlyIds().allocate(PersonRepository.OBJECT_TYPE);
            ctx.persons().insert(id, friendlyId.number(), status, n, ctx.clock().instant(), actor.userId());
            List<FieldChange> changes = new ArrayList<>(List.of(
                    FieldChange.set("friendly_id", FieldClass.IMMUTABLE, friendlyId.value()),
                    FieldChange.set("living_status", FieldClass.CORRECTABLE, status),
                    FieldChange.set("note", FieldClass.CORRECTABLE, n)));
            ctx.recorder().record(actor, PersonRepository.OBJECT_TYPE, id, ChangeKinds.CREATED, changes, null);
            if (name != null) {
                UUID nameId = insertName(actor, id, name, fields, 1, "(preferred)");
                ctx.persons().setFirstPreferredName(id, nameId);
            }
            return ctx.persons().find(id).orElseThrow();
        });
    }

    public Person correct(Actor actor, UUID personId, long expectedVersion, LivingStatus living, String note, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        LivingStatus status = living == null ? LivingStatus.UNKNOWN : living;
        String n = Texts.optional(note, "The note", 8000, true);
        return ctx.tx().execute(s -> {
            Person p = lockForUpdate(actor, personId, expectedVersion);
            return update(actor, p, p.displayNameId(), status, n, List.of(
                    FieldChange.of("living_status", FieldClass.CORRECTABLE, p.livingStatus(), status),
                    FieldChange.of("note", FieldClass.CORRECTABLE, p.note(), n)), reason);
        });
    }

    /** Chooses which Name is shown; every other Name stays (P-001). Null for none. */
    public Person prefer(Actor actor, UUID personId, long expectedVersion, UUID nameId, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            Person p = lockForUpdate(actor, personId, expectedVersion);
            PersonName name = nameId == null ? null : name(personId, nameId);
            if (name != null && name.deleted()) {
                throw new RuleViolationException("The Name is deleted.");
            }
            return update(actor, p, nameId, p.livingStatus(), p.note(), List.of(preferredChange(p, nameId)), reason);
        });
    }

    /** The wording for the reader of the history. Which Name is preferred is decided by its row, in {@link #update}. */
    private FieldChange preferredChange(Person p, UUID nameId) {
        List<PersonName> all = ctx.persons().names(List.of(p.personId()), true);
        return FieldChange.of("preferred_name", FieldClass.CORRECTABLE, described(all, p.displayNameId()), described(all, nameId));
    }

    /** The Name as written, and which row it is if the Person has another Name with the same wording. */
    private static String described(List<PersonName> all, UUID nameId) {
        if (nameId == null) {
            return null;
        }
        PersonName name = all.stream().filter(n -> n.personNameId().equals(nameId)).findFirst().orElseThrow();
        boolean alone = all.stream().filter(n -> n.nameAsWritten().equals(name.nameAsWritten())).count() == 1;
        return name.nameAsWritten() + (alone ? "" : " (" + name.rowLabel() + ")");
    }

    private Person update(Actor actor, Person p, UUID displayNameId, LivingStatus living, String note,
                          List<FieldChange> changes, String reason) {
        if (Objects.equals(displayNameId, p.displayNameId()) && changes.stream().noneMatch(FieldChange::changed)) {
            return p;
        }
        if (!ctx.persons().update(p.personId(), p.version(), displayNameId, living, note)) {
            throw new ConflictException(PeopleAccess.PERSON);
        }
        ctx.recorder().record(actor, PersonRepository.OBJECT_TYPE, p.personId(), ChangeKinds.CORRECTED, changes, reason);
        return ctx.persons().find(p.personId()).orElseThrow();
    }

    /** Recoverable. Names, relationships and decisions about the Person stay as they are. */
    public Person delete(Actor actor, UUID personId, long expectedVersion, String reason) {
        return lifecycle(actor, personId, expectedVersion, PersonLifecycle.DELETED, ChangeKinds.DELETED, reason);
    }

    public Person restore(Actor actor, UUID personId, long expectedVersion, String reason) {
        return lifecycle(actor, personId, expectedVersion, PersonLifecycle.ACTIVE, ChangeKinds.RESTORED, reason);
    }

    private Person lifecycle(Actor actor, UUID personId, long expectedVersion, PersonLifecycle to, String kind, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            Person p = PeopleAccess.lock(ctx, actor, personId);
            requireVersion(p, expectedVersion);
            if (p.lifecycle() == to) {
                throw new RuleViolationException("The Person is " + to.name().toLowerCase(java.util.Locale.ROOT) + ".");
            }
            boolean deleting = to == PersonLifecycle.DELETED;
            if (!ctx.persons().updateLifecycle(personId, expectedVersion, to, deleting ? ctx.clock().instant() : null,
                    deleting ? actor.userId() : null)) {
                throw new ConflictException(PeopleAccess.PERSON);
            }
            ctx.recorder().record(actor, PersonRepository.OBJECT_TYPE, personId, kind,
                    List.of(FieldChange.of("lifecycle", FieldClass.CORRECTABLE, p.lifecycle(), to)), reason);
            return ctx.persons().find(personId).orElseThrow();
        });
    }

    private Person lockForUpdate(Actor actor, UUID personId, long expectedVersion) {
        Person p = PeopleAccess.lock(ctx, actor, personId);
        requireVersion(p, expectedVersion);
        PeopleAccess.requireActive(p);
        return p;
    }

    private static void requireVersion(Person p, long expectedVersion) {
        if (p.version() != expectedVersion) {
            throw new ConflictException(PeopleAccess.PERSON);
        }
    }

    // ---- Names -----------------------------------------------------------------------------------

    /** Adds a Name beside those already there (A-010). */
    public PersonName addName(Actor actor, UUID personId, NameInput input) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            NameFields fields = checked(actor, input, null);
            PeopleAccess.requireActive(PeopleAccess.lockShared(ctx, actor, personId));
            return ctx.persons().name(insertName(actor, personId, input, fields, ctx.persons().nextNameSequence(personId), null))
                    .orElseThrow();
        });
    }

    public PersonName correctName(Actor actor, UUID personId, UUID nameId, long expectedVersion, NameInput input, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            // The Name is read before its Person is locked, because the provenance is locked before both. The versions decide.
            PersonName n = visibleName(actor, personId, nameId);
            NameFields f = checked(actor, input, n);
            PeopleAccess.requireActive(PeopleAccess.lockShared(ctx, actor, personId));
            requireCurrent(n, expectedVersion);
            String from = Dates.expression(input.validFrom(), "The first date");
            String to = Dates.expression(input.validTo(), "The last date");
            List<FieldChange> changes = new ArrayList<>(List.of(
                    FieldChange.of("name_as_written", FieldClass.CORRECTABLE, n.nameAsWritten(), f.nameAsWritten()),
                    FieldChange.of("name_type", FieldClass.CORRECTABLE, n.nameType(), f.nameType()),
                    FieldChange.of("prefix", FieldClass.CORRECTABLE, n.prefix(), f.prefix()),
                    FieldChange.of("given", FieldClass.CORRECTABLE, n.given(), f.given()),
                    FieldChange.of("surname", FieldClass.CORRECTABLE, n.surname(), f.surname()),
                    FieldChange.of("suffix", FieldClass.CORRECTABLE, n.suffix(), f.suffix())));
            Dates.changes(changes, "valid_from", n.validFrom(), from);
            Dates.changes(changes, "valid_to", n.validTo(), to);
            provenances.changes(changes, n.provenance(), f.provenance());
            if (changes.stream().noneMatch(FieldChange::changed)) {
                return n;
            }
            updateName(n, withDates(f, dates.correct(actor, n.validFrom(), from), dates.correct(actor, n.validTo(), to)));
            return recorded(actor, n, ChangeKinds.CORRECTED, changes, reason);
        });
    }

    /** Confirms an interpretation of one of the Name's dates, or clears it when {@code reading} is null (HD-7). */
    public PersonName interpretNameDate(Actor actor, UUID personId, UUID nameId, long expectedVersion, NameDate which,
                                        DateInterpretation reading, InterpretationOrigin origin) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            PeopleAccess.requireActive(PeopleAccess.lockShared(ctx, actor, personId));
            PersonName n = name(personId, nameId);
            requireCurrent(n, expectedVersion);
            StoredHistoricalDate d = which == NameDate.VALID_FROM ? n.validFrom() : n.validTo();
            if (d == null) {
                throw new NotFoundException("The date");
            }
            FieldChange change = dates.interpret(actor, d, reading, origin, which == NameDate.VALID_FROM ? "valid_from" : "valid_to");
            updateName(n, withDates(fields(n), id(n.validFrom()), id(n.validTo())));
            return recorded(actor, n, ChangeKinds.INTERPRETED, List.of(change), null);
        });
    }

    /** Recoverable. A deleted Name is no longer the preferred one; another is not chosen. */
    public PersonName deleteName(Actor actor, UUID personId, UUID nameId, long expectedVersion, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            Person p = PeopleAccess.lock(ctx, actor, personId);
            PeopleAccess.requireActive(p);
            PersonName n = name(personId, nameId);
            requireCurrent(n, expectedVersion);
            if (nameId.equals(p.displayNameId())) {
                update(actor, p, null, p.livingStatus(), p.note(), List.of(preferredChange(p, null)), reason);
            }
            return nameLifecycle(actor, n, PersonLifecycle.DELETED, ChangeKinds.DELETED, reason);
        });
    }

    public PersonName restoreName(Actor actor, UUID personId, UUID nameId, long expectedVersion, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            PeopleAccess.requireActive(PeopleAccess.lockShared(ctx, actor, personId));
            PersonName n = name(personId, nameId);
            if (n.version() != expectedVersion) {
                throw new ConflictException(NAME);
            }
            if (!n.deleted()) {
                throw new RuleViolationException("The Name is not deleted.");
            }
            return nameLifecycle(actor, n, PersonLifecycle.ACTIVE, ChangeKinds.RESTORED, reason);
        });
    }

    private PersonName nameLifecycle(Actor actor, PersonName n, PersonLifecycle to, String kind, String reason) {
        boolean deleting = to == PersonLifecycle.DELETED;
        if (!ctx.persons().updateNameLifecycle(n.personNameId(), n.version(), to, deleting ? ctx.clock().instant() : null,
                deleting ? actor.userId() : null)) {
            throw new ConflictException(NAME);
        }
        return recorded(actor, n, kind, List.of(FieldChange.of("lifecycle", FieldClass.CORRECTABLE, n.lifecycle(), to)), reason);
    }

    private UUID insertName(Actor actor, UUID personId, NameInput input, NameFields f, int sequence, String mark) {
        UUID id = GlobalIds.newId();
        String from = Dates.expression(input.validFrom(), "The first date");
        String to = Dates.expression(input.validTo(), "The last date");
        ctx.persons().insertName(id, personId, withDates(f, dates.create(actor, from), dates.create(actor, to)), sequence,
                ctx.clock().instant(), actor.userId());
        List<FieldChange> changes = new ArrayList<>(List.of(
                FieldChange.set("name_as_written", FieldClass.CORRECTABLE, f.nameAsWritten()),
                FieldChange.set("name_type", FieldClass.CORRECTABLE, f.nameType()),
                FieldChange.set("prefix", FieldClass.CORRECTABLE, f.prefix()),
                FieldChange.set("given", FieldClass.CORRECTABLE, f.given()),
                FieldChange.set("surname", FieldClass.CORRECTABLE, f.surname()),
                FieldChange.set("suffix", FieldClass.CORRECTABLE, f.suffix()),
                FieldChange.set("valid_from", FieldClass.CORRECTABLE, from),
                FieldChange.set("valid_to", FieldClass.CORRECTABLE, to)));
        provenances.changes(changes, Provenance.NONE, f.provenance());
        ctx.recorder().record(actor, PersonRepository.OBJECT_TYPE, personId, ChangeKinds.CREATED, changes,
                PersonName.rowLabel(id, sequence) + (mark == null ? "" : " " + mark));
        return id;
    }

    private PersonName recorded(Actor actor, PersonName n, String kind, List<FieldChange> changes, String reason) {
        ctx.recorder().record(actor, PersonRepository.OBJECT_TYPE, n.personId(), kind, changes,
                n.rowLabel() + (reason == null || reason.isBlank() ? "" : ": " + reason.strip()));
        return ctx.persons().name(n.personNameId()).orElseThrow();
    }

    private void updateName(PersonName n, NameFields f) {
        if (!ctx.persons().updateName(n.personNameId(), n.version(), f)) {
            throw new ConflictException(NAME);
        }
    }

    private PersonName name(UUID personId, UUID nameId) {
        return ctx.persons().name(nameId).filter(n -> n.personId().equals(personId)).orElseThrow(() -> new NotFoundException(NAME));
    }

    private PersonName visibleName(Actor actor, UUID personId, UUID nameId) {
        get(actor, personId);
        return name(personId, nameId);
    }

    private static void requireCurrent(PersonName n, long expectedVersion) {
        if (n.version() != expectedVersion) {
            throw new ConflictException(NAME);
        }
        if (n.deleted()) {
            throw new RuleViolationException("The Name is deleted. Restore it first.");
        }
    }

    /** Checks the input and resolves (and locks) its provenance. The dates are left open. */
    private NameFields checked(Actor actor, NameInput i, PersonName current) {
        return new NameFields(Texts.required(i.nameAsWritten(), "The Name as written", 500),
                Texts.optional(i.given(), "The given name", 200), Texts.optional(i.surname(), "The surname", 200),
                Texts.optional(i.prefix(), "The prefix", 100), Texts.optional(i.suffix(), "The suffix", 100),
                ctx.vocabularies().requireUsable(Vocabulary.PERSON_NAME_TYPE, i.nameType(), current == null ? null : current.nameType()),
                null, null, provenances.resolve(actor, i.provenance(), current == null ? Provenance.NONE : current.provenance()));
    }

    private static NameFields fields(PersonName n) {
        return new NameFields(n.nameAsWritten(), n.given(), n.surname(), n.prefix(), n.suffix(), n.nameType(),
                id(n.validFrom()), id(n.validTo()), n.provenance());
    }

    private static NameFields withDates(NameFields f, UUID from, UUID to) {
        return new NameFields(f.nameAsWritten(), f.given(), f.surname(), f.prefix(), f.suffix(), f.nameType(), from, to, f.provenance());
    }

    private static UUID id(StoredHistoricalDate d) {
        return d == null ? null : d.id();
    }
}
