package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.history.ChangeKinds;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.records.Texts;
import org.genealogyarchive.records.VocabularyService;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Relationship types (D4-11), by the rules of the other vocabularies (D3-08): Administrators add, relabel and retire them;
 * they are never deleted. Code, direction and category are permanent, because relationships depend on them.
 */
public final class RelationshipTypeService {

    private final PeopleContext ctx;

    RelationshipTypeService(PeopleContext ctx) {
        this.ctx = ctx;
    }

    public List<RelationshipType> all(Actor actor) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        return ctx.relationships().types();
    }

    /** Types offered for new relationships. */
    public List<RelationshipType> active(Actor actor) {
        return all(actor).stream().filter(t -> !t.retired()).toList();
    }

    /** @param inverseLabel the other Person's role; left out for an undirected type, where both roles are the same */
    public RelationshipType add(Actor actor, String code, String label, String inverseLabel, boolean directed,
                                RelationshipType.Category category, String description) {
        AccessPolicy.require(actor, Permission.MANAGE_VOCABULARIES);
        String c = VocabularyService.requireCode(code);
        Labels l = labels(directed, label, inverseLabel);
        String d = Texts.optional(description, "The description", 2000, true);
        if (category == null) {
            throw new RuleViolationException("The category is needed.");
        }
        return ctx.tx().execute(s -> {
            if (!ctx.relationships().insertType(new RelationshipType(c, l.label(), l.inverse(), directed, category, d, false, 1))) {
                throw new RuleViolationException("The code " + c + " already exists (codes are never reused).");
            }
            record(actor, c, ChangeKinds.CREATED, List.of(
                    FieldChange.set(field(c, "label"), FieldClass.CORRECTABLE, l.label()),
                    FieldChange.set(field(c, "inverse"), FieldClass.CORRECTABLE, l.inverse()),
                    FieldChange.set(field(c, "directed"), FieldClass.IMMUTABLE, directed),
                    FieldChange.set(field(c, "category"), FieldClass.IMMUTABLE, category),
                    FieldChange.set(field(c, "description"), FieldClass.CORRECTABLE, d)));
            return ctx.relationships().type(c).orElseThrow();
        });
    }

    public RelationshipType correct(Actor actor, String code, long expectedVersion, String label, String inverseLabel,
                                    String description, boolean retired) {
        AccessPolicy.require(actor, Permission.MANAGE_VOCABULARIES);
        String d = Texts.optional(description, "The description", 2000, true);
        return ctx.tx().execute(s -> {
            RelationshipType t = ctx.relationships().type(code).orElseThrow(() -> new NotFoundException("The term"));
            if (t.version() != expectedVersion) {
                throw new ConflictException("The term");
            }
            Labels l = labels(t.directed(), label, inverseLabel);
            List<FieldChange> changes = List.of(
                    FieldChange.of(field(code, "label"), FieldClass.CORRECTABLE, t.label(), l.label()),
                    FieldChange.of(field(code, "inverse"), FieldClass.CORRECTABLE, t.inverseLabel(), l.inverse()),
                    FieldChange.of(field(code, "description"), FieldClass.CORRECTABLE, t.description(), d),
                    FieldChange.of(field(code, "retired"), FieldClass.CORRECTABLE, t.retired(), retired));
            if (changes.stream().noneMatch(FieldChange::changed)) {
                return t;
            }
            if (!ctx.relationships().updateType(code, expectedVersion, l.label(), l.inverse(), d, retired)) {
                throw new ConflictException("The term");
            }
            record(actor, code, retired && !t.retired() ? ChangeKinds.RETIRED : ChangeKinds.CORRECTED, changes);
            return ctx.relationships().type(code).orElseThrow();
        });
    }

    private record Labels(String label, String inverse) {
    }

    private static Labels labels(boolean directed, String label, String inverseLabel) {
        String l = Texts.required(label, "The label", 100);
        if (directed) {
            return new Labels(l, Texts.required(inverseLabel, "The label of the other Person's role", 100));
        }
        String inverse = Texts.optional(inverseLabel, "The label of the other Person's role", 100);
        if (inverse != null && !Objects.equals(inverse, l)) {
            throw new RuleViolationException("In an undirected relationship both Persons have the same role.");
        }
        return new Labels(l, l);
    }

    private void record(Actor actor, String code, String kind, List<FieldChange> changes) {
        ctx.vocabularies().record(actor, "Relationship type " + code, kind, changes);
    }

    private static String field(String code, String attribute) {
        return "relationship_" + code.toLowerCase(Locale.ROOT) + "_" + attribute;
    }
}
