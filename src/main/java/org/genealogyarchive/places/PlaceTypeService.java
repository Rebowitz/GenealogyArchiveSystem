package org.genealogyarchive.places;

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

/**
 * Place types (D4-18, U-1), by the rules of the other vocabularies (D3-08): Administrators add, relabel and retire them;
 * they are never deleted. Code and category are permanent.
 */
public final class PlaceTypeService {

    private final PlaceContext ctx;

    PlaceTypeService(PlaceContext ctx) {
        this.ctx = ctx;
    }

    public List<PlaceType> all(Actor actor) {
        AccessPolicy.require(actor, Permission.VIEW_ARCHIVE);
        return ctx.places().types();
    }

    /** Types offered for new use. */
    public List<PlaceType> active(Actor actor) {
        return all(actor).stream().filter(t -> !t.retired()).toList();
    }

    public PlaceType add(Actor actor, String code, String label, PlaceType.Category category, String description) {
        AccessPolicy.require(actor, Permission.MANAGE_VOCABULARIES);
        String c = VocabularyService.requireCode(code);
        String l = Texts.required(label, "The label", 100);
        String d = Texts.optional(description, "The description", 2000, true);
        if (category == null) {
            throw new RuleViolationException("The category is needed.");
        }
        return ctx.tx().execute(s -> {
            if (!ctx.places().insertType(c, l, category, d)) {
                throw new RuleViolationException("The code " + c + " already exists (codes are never reused).");
            }
            record(actor, c, ChangeKinds.CREATED, List.of(
                    FieldChange.set(field(c, "label"), FieldClass.CORRECTABLE, l),
                    FieldChange.set(field(c, "category"), FieldClass.IMMUTABLE, category),
                    FieldChange.set(field(c, "description"), FieldClass.CORRECTABLE, d)));
            return ctx.places().type(c).orElseThrow();
        });
    }

    public PlaceType correct(Actor actor, String code, long expectedVersion, String label, String description, boolean retired) {
        AccessPolicy.require(actor, Permission.MANAGE_VOCABULARIES);
        String l = Texts.required(label, "The label", 100);
        String d = Texts.optional(description, "The description", 2000, true);
        return ctx.tx().execute(s -> {
            PlaceType t = ctx.places().type(code).orElseThrow(() -> new NotFoundException("The term"));
            if (t.version() != expectedVersion) {
                throw new ConflictException("The term");
            }
            List<FieldChange> changes = List.of(
                    FieldChange.of(field(code, "label"), FieldClass.CORRECTABLE, t.label(), l),
                    FieldChange.of(field(code, "description"), FieldClass.CORRECTABLE, t.description(), d),
                    FieldChange.of(field(code, "retired"), FieldClass.CORRECTABLE, t.retired(), retired));
            if (changes.stream().noneMatch(FieldChange::changed)) {
                return t;
            }
            if (!ctx.places().updateType(code, expectedVersion, l, d, retired)) {
                throw new ConflictException("The term");
            }
            record(actor, code, retired && !t.retired() ? ChangeKinds.RETIRED : ChangeKinds.CORRECTED, changes);
            return ctx.places().type(code).orElseThrow();
        });
    }

    /** The normalized code of a type chosen for a Place: it exists, and is not retired unless the Place already has it. */
    String requireUsable(String code, String current) {
        String c = VocabularyService.normalizeCode(code);
        if (c == null) {
            return null;
        }
        PlaceType t = ctx.places().type(c).orElseThrow(() -> new RuleViolationException("Unknown place type " + c + "."));
        if (t.retired() && !c.equals(current)) {
            throw new RuleViolationException("The place type " + c + " is retired and is not used for new entries.");
        }
        return c;
    }

    private void record(Actor actor, String code, String kind, List<FieldChange> changes) {
        ctx.vocabularies().record(actor, "Place type " + code, kind, changes);
    }

    private static String field(String code, String attribute) {
        return "place_type_" + code.toLowerCase(Locale.ROOT) + "_" + attribute;
    }
}
