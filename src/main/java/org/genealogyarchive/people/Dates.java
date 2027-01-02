package org.genealogyarchive.people;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.data.HistoricalDateRepository;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateValidation;
import org.genealogyarchive.dates.DateWords;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.identity.GlobalIds;
import org.genealogyarchive.records.Texts;
import org.genealogyarchive.service.ConflictException;
import org.genealogyarchive.service.RuleViolationException;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The Historical Dates of Names, relationships and jurisdiction links (ADR-0012 s.2; HD-7), for People and Places alike.
 * The expression is stored as written and is the authority (A-004). An interpretation is stored only when a researcher confirms it, and then exactly as confirmed:
 * nothing is taken from the owner, its Persons or Places, its Record or any other date, and dates are never compared.
 * All of these run inside the transaction that changes the owner, whose lock and version guard them.
 */
public final class Dates {

    private final HistoricalDateRepository dates;
    private final Clock clock;

    public Dates(HistoricalDateRepository dates, Clock clock) {
        this.dates = dates;
        this.clock = clock;
    }

    public static String expression(String value, String what) {
        return Texts.optional(value, what, 500);
    }

    /** What a new owner's date becomes; null without an expression. */
    public UUID create(Actor actor, String expression) {
        if (expression == null) {
            return null;
        }
        StoredHistoricalDate d = StoredHistoricalDate.uninterpreted(GlobalIds.newId(), expression, clock.instant(),
                actor.userId());
        dates.insert(d);
        return d.id();
    }

    /**
     * Applies a corrected expression. A confirmed interpretation stays, and is stale from then on until it is confirmed
     * again or cleared. Without an expression the owner no longer has a date; the former one stays stored, unused.
     */
    public UUID correct(Actor actor, StoredHistoricalDate current, String expression) {
        if (current == null || expression == null) {
            return current == null ? create(actor, expression) : null;
        }
        if (!expression.equals(current.expression())) {
            update(new StoredHistoricalDate(current.id(), expression, current.interpretedExpression(), current.interpretation(),
                    current.origin(), current.confirmedBy(), current.confirmedAt(), current.envelope(), current.createdAt(),
                    current.createdBy(), current.version()), current.version());
        }
        return current.id();
    }

    /** Confirms {@code reading} against the present expression, or clears the interpretation when it is null. */
    public FieldChange interpret(Actor actor, StoredHistoricalDate current, DateInterpretation reading, InterpretationOrigin origin,
                                 String field) {
        if (reading == null || reading.form() == DateForm.NOT_INTERPRETED) {
            if (current.interpretedExpression() == null) {
                throw new RuleViolationException("The date has no interpretation to clear.");
            }
            update(StoredHistoricalDate.uninterpreted(current.id(), current.expression(), current.createdAt(), current.createdBy()),
                    current.version());
            return FieldChange.of(field + "_interpretation", FieldClass.INTERPRETIVE, words(current), null);
        }
        DateValidation.Result checked = DateValidation.validate(reading);
        if (!checked.valid()) {
            throw new RuleViolationException("The interpretation was not saved. " + String.join(" ", checked.errors()));
        }
        StoredHistoricalDate c = StoredHistoricalDate.confirmed(current.id(), current.expression(), reading,
                Objects.requireNonNull(origin, "origin"), clock.instant(), actor.userId());
        update(c, current.version());
        return FieldChange.of(field + "_interpretation", FieldClass.INTERPRETIVE, words(current), words(c));
    }

    /** The date as it was read with its owner: a change made meanwhile is a conflict. */
    private void update(StoredHistoricalDate d, long expectedVersion) {
        if (!dates.update(d, expectedVersion)) {
            throw new ConflictException("The date");
        }
    }

    static String words(StoredHistoricalDate d) {
        String words = DateWords.describe(d.interpretation());
        return words == null ? null : words + ", read from \"" + d.interpretedExpression() + "\"";
    }

    public static void changes(List<FieldChange> changes, String field, StoredHistoricalDate before, String after) {
        changes.add(FieldChange.of(field, FieldClass.CORRECTABLE, before == null ? null : before.expression(), after));
    }
}
