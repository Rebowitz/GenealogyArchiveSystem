package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.PersonRelationshipRepository;
import org.genealogyarchive.data.PersonRelationshipRepository.Qualifier;
import org.genealogyarchive.data.PersonRelationshipRepository.RelationshipFields;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.records.VocabularyService;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Person Relationships as entered by a researcher (BUILD-SPEC s.15, s.61; P-002 to P-009; D4-07, D4-08). One entry creates
 * one relationship and nothing else: parents do not become spouses, a guardian is no parent, a grandparent needs no
 * parent in between, and no Person is ever created. Any number of parents may be recorded, and dates and ages are never
 * compared. A relationship entered by mistake is withdrawn, which is final.
 *
 * <p>Locks (W7): the Record named as provenance, both Persons FOR SHARE in UUID order, then the relationship's own row.
 */
public final class RelationshipService {

    private static final String RELATIONSHIP = "The relationship";

    /** What can be corrected. {@code qualifier} applies to parentage only; without one it is UNSPECIFIED. */
    public record Details(String qualifier, String periodStart, String periodEnd, ProvenanceInput provenance) {

        public static final Details NONE = new Details(null, null, null, ProvenanceInput.NONE);
    }

    /** Which date of a relationship. */
    public enum PeriodDate { START, END }

    /** A relationship seen from one of its Persons: {@code role} is what the other Person is to them. */
    public record RelationshipView(PersonRelationship relationship, String role, Person other, String qualifierLabel,
                                   ProvenanceView provenance) {
    }

    private final PeopleContext ctx;
    private final Dates dates;
    private final Provenances provenances;

    RelationshipService(PeopleContext ctx) {
        this.ctx = ctx;
        this.dates = new Dates(ctx.dates(), ctx.clock());
        this.provenances = new Provenances(ctx.records());
    }

    /** A Person's relationships with the Persons the reader may see. The others are not mentioned. */
    public List<RelationshipView> ofPerson(Actor actor, UUID personId) {
        requireVisible(actor, personId);
        List<PersonRelationship> all = ctx.relationships().ofPerson(personId);
        Set<UUID> others = new HashSet<>();
        all.forEach(r -> others.add(r.other(personId)));
        Map<UUID, Person> persons = ctx.persons().findAll(others);
        Map<String, RelationshipType> types = ctx.relationships().types().stream()
                .collect(java.util.stream.Collectors.toMap(RelationshipType::code, t -> t));
        Map<String, String> qualifiers = ctx.relationships().qualifiers().stream()
                .collect(java.util.stream.Collectors.toMap(Qualifier::code, Qualifier::label));
        List<RelationshipView> out = new ArrayList<>();
        for (PersonRelationship r : all) {
            Person other = persons.get(r.other(personId));
            if (PeopleAccess.canSee(actor, other)) {
                RelationshipType t = types.get(r.typeCode());
                out.add(new RelationshipView(r, r.personAId().equals(personId) ? t.inverseLabel() : t.label(), other,
                        r.parentageQualifier() == null ? null : qualifiers.get(r.parentageQualifier()),
                        provenances.view(actor, r.provenance())));
            }
        }
        // Grouped by what the others are to this Person; within a group in the order of entry.
        out.sort(java.util.Comparator.comparing(RelationshipView::role));
        return out;
    }

    public PersonRelationship get(Actor actor, UUID relationshipId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        PersonRelationship r = ctx.relationships().find(relationshipId).orElseThrow(() -> new NotFoundException(RELATIONSHIP));
        Map<UUID, Person> persons = ctx.persons().findAll(List.of(r.personAId(), r.personBId()));
        if (persons.values().stream().anyMatch(p -> !PeopleAccess.canSee(actor, p))) {
            throw new NotFoundException(RELATIONSHIP);
        }
        return r;
    }

    public List<ChangeRecord> history(Actor actor, UUID relationshipId, HistoryService history) {
        get(actor, relationshipId);
        return history.forObject(actor, PersonRelationshipRepository.OBJECT_TYPE, relationshipId);
    }

    public List<Qualifier> qualifiers(Actor actor) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        return ctx.relationships().qualifiers();
    }

    /** Person A holds the role that the type's label names: for PARENT_CHILD, {@code personA} is the parent. */
    public PersonRelationship create(Actor actor, String typeCode, UUID personA, UUID personB, Details details) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        if (personA.equals(personB)) {
            requireVisible(actor, personA);
            throw new RuleViolationException("A relationship needs two different Persons.");
        }
        return ctx.tx().execute(s -> {
            RelationshipType type = usable(typeCode);
            String qualifier = qualifier(type, details.qualifier());
            Provenance provenance = provenances.resolve(actor, details.provenance(), Provenance.NONE);
            Map<UUID, Person> persons = PeopleAccess.lockBoth(ctx, actor, personA, personB);
            persons.values().forEach(PeopleAccess::requireActive);
            String start = Dates.expression(details.periodStart(), "The start");
            String end = Dates.expression(details.periodEnd(), "The end");
            UUID id = GlobalIds.newId();
            ctx.relationships().insert(id, type.code(), personA, personB, new RelationshipFields(qualifier,
                    dates.create(actor, start), dates.create(actor, end), provenance), ctx.clock().instant(), actor.userId());
            List<FieldChange> changes = new ArrayList<>(List.of(
                    FieldChange.set("relationship_type", FieldClass.IMMUTABLE, type.code()),
                    FieldChange.set("person_a", FieldClass.IMMUTABLE, persons.get(personA).friendlyId()),
                    FieldChange.set("person_b", FieldClass.IMMUTABLE, persons.get(personB).friendlyId()),
                    FieldChange.set("parentage_qualifier", FieldClass.INTERPRETIVE, qualifier),
                    FieldChange.set("period_start", FieldClass.CORRECTABLE, start),
                    FieldChange.set("period_end", FieldClass.CORRECTABLE, end)));
            provenances.changes(changes, Provenance.NONE, provenance);
            ctx.recorder().record(actor, PersonRelationshipRepository.OBJECT_TYPE, id, ChangeKinds.CREATED, changes, null);
            return ctx.relationships().find(id).orElseThrow();
        });
    }

    public PersonRelationship correct(Actor actor, UUID relationshipId, long expectedVersion, Details details, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            PersonRelationship r = get(actor, relationshipId);
            String qualifier = qualifier(ctx.relationships().type(r.typeCode()).orElseThrow(), details.qualifier());
            Provenance provenance = provenances.resolve(actor, details.provenance(), r.provenance());
            r = lockCurrent(actor, r, expectedVersion);
            String start = Dates.expression(details.periodStart(), "The start");
            String end = Dates.expression(details.periodEnd(), "The end");
            List<FieldChange> changes = new ArrayList<>(List.of(FieldChange.of("parentage_qualifier", FieldClass.INTERPRETIVE,
                    r.parentageQualifier(), qualifier)));
            Dates.changes(changes, "period_start", r.periodStart(), start);
            Dates.changes(changes, "period_end", r.periodEnd(), end);
            provenances.changes(changes, r.provenance(), provenance);
            if (changes.stream().noneMatch(FieldChange::changed)) {
                return r;
            }
            update(r, new RelationshipFields(qualifier, dates.correct(actor, r.periodStart(), start),
                    dates.correct(actor, r.periodEnd(), end), provenance));
            return recorded(actor, r, ChangeKinds.CORRECTED, changes, reason);
        });
    }

    /** Confirms an interpretation of a date of the period, or clears it when {@code reading} is null (HD-7). */
    public PersonRelationship interpretDate(Actor actor, UUID relationshipId, long expectedVersion, PeriodDate which,
                                            DateInterpretation reading, InterpretationOrigin origin) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            PersonRelationship r = lockCurrent(actor, get(actor, relationshipId), expectedVersion);
            StoredHistoricalDate d = which == PeriodDate.START ? r.periodStart() : r.periodEnd();
            if (d == null) {
                throw new NotFoundException("The date");
            }
            FieldChange change = dates.interpret(actor, d, reading, origin, which == PeriodDate.START ? "period_start" : "period_end");
            update(r, new RelationshipFields(r.parentageQualifier(), id(r.periodStart()), id(r.periodEnd()), r.provenance()));
            return recorded(actor, r, ChangeKinds.INTERPRETED, List.of(change), null);
        });
    }

    /** Final. The relationship stays visible as withdrawn, with who withdrew it and why. */
    public PersonRelationship withdraw(Actor actor, UUID relationshipId, long expectedVersion, String reason) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        return ctx.tx().execute(s -> {
            PersonRelationship r = lockCurrent(actor, get(actor, relationshipId), expectedVersion);
            if (!ctx.relationships().withdraw(relationshipId, expectedVersion, ctx.clock().instant(), actor.userId())) {
                throw new ConflictException(RELATIONSHIP);
            }
            return recorded(actor, r, ChangeKinds.WITHDRAWN, List.of(FieldChange.of("lifecycle", FieldClass.CORRECTABLE,
                    RelationshipLifecycle.ACTIVE, RelationshipLifecycle.WITHDRAWN)), reason);
        });
    }

    /** Locks both Persons and reads the relationship again: it can have changed while they were waited for. */
    private PersonRelationship lockCurrent(Actor actor, PersonRelationship r, long expectedVersion) {
        PeopleAccess.lockBoth(ctx, actor, r.personAId(), r.personBId());
        PersonRelationship now = ctx.relationships().find(r.relationshipId()).orElseThrow();
        if (now.version() != expectedVersion) {
            throw new ConflictException(RELATIONSHIP);
        }
        if (now.withdrawn()) {
            throw new RuleViolationException("The relationship is withdrawn and no longer changes. Enter the right one as a new relationship.");
        }
        return now;
    }

    private void update(PersonRelationship r, RelationshipFields f) {
        if (!ctx.relationships().update(r.relationshipId(), r.version(), f)) {
            throw new ConflictException(RELATIONSHIP);
        }
    }

    private PersonRelationship recorded(Actor actor, PersonRelationship r, String kind, List<FieldChange> changes, String reason) {
        ctx.recorder().record(actor, PersonRelationshipRepository.OBJECT_TYPE, r.relationshipId(), kind, changes, reason);
        return ctx.relationships().find(r.relationshipId()).orElseThrow();
    }

    private void requireVisible(Actor actor, UUID personId) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        ctx.persons().find(personId).filter(p -> PeopleAccess.canSee(actor, p))
                .orElseThrow(() -> new NotFoundException(PeopleAccess.PERSON));
    }

    private RelationshipType usable(String typeCode) {
        String code = VocabularyService.normalizeCode(typeCode);
        if (code == null) {
            throw new RuleViolationException("The kind of relationship is needed.");
        }
        RelationshipType t = ctx.relationships().type(code)
                .orElseThrow(() -> new RuleViolationException("Unknown relationship type " + code + "."));
        if (t.retired()) {
            throw new RuleViolationException("The relationship type " + code + " is retired and is not used for new entries.");
        }
        return t;
    }

    private String qualifier(RelationshipType type, String entered) {
        String code = VocabularyService.normalizeCode(entered);
        if (!type.parentage()) {
            if (code != null) {
                throw new RuleViolationException("Biological, adoptive, step and foster apply to parents only.");
            }
            return null;
        }
        if (code == null) {
            return "UNSPECIFIED";
        }
        if (ctx.relationships().qualifiers().stream().noneMatch(q -> q.code().equals(code))) {
            throw new RuleViolationException("Unknown kind of parentage " + code + ".");
        }
        return code;
    }

    private static UUID id(StoredHistoricalDate d) {
        return d == null ? null : d.id();
    }
}
