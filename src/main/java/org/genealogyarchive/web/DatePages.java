package org.genealogyarchive.web;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.dates.CalendarSystem;
import org.genealogyarchive.dates.DateExpressionParser;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DateModifier;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.dates.DateWords;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.dates.YearStart;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;
import org.springframework.ui.Model;

/**
 * The page of one Historical Date, for People and Places alike (plan s.7, item 7). It shows what the parser reads in the
 * expression as a proposal: it is stored only when the researcher confirms it (D4-06).
 */
final class DatePages {

    private DatePages() {
    }

    /** One point of a date as its form sends it. */
    public record PointForm(Integer year, Integer dualYear, Integer month, Integer day, DateModifier modifier, boolean uncertain) {

        static PointForm of(DatePoint p) {
            return p == null ? new PointForm(null, null, null, null, DateModifier.EXACT, false)
                    : new PointForm(p.year(), p.dualYear(), p.month(), p.day(), p.modifier(), p.uncertain());
        }

        DatePoint point() {
            return new DatePoint(year, month, day, modifier, uncertain, dualYear);
        }
    }

    /** A date in the page: the expression, its interpretation in words, and where it is interpreted. */
    public record DateView(String expression, String words, boolean stale, String interpretedExpression, String path) {

        static DateView of(StoredHistoricalDate d, String path) {
            return d == null ? null : new DateView(d.expression(), DateWords.describe(d.interpretation()), d.interpretationStale(),
                    d.interpretedExpression(), path);
        }
    }

    /** The structured editor's fields; an unticked box is not sent at all. {@code proposed} says that the form was filled from the parser's reading. */
    public record DateFields(DateForm form, CalendarSystem calendar, YearStart yearStart, Boolean proposed,
                             Integer year1, Integer dual1, Integer month1, Integer day1, DateModifier modifier1, Boolean uncertain1,
                             Integer year2, Integer dual2, Integer month2, Integer day2, DateModifier modifier2, Boolean uncertain2) {

        /** Fields that the form does not use are refused when filled, not dropped: nothing entered is lost silently. */
        DateInterpretation reading(String action) {
            if (action.equals("clear")) {
                return null;
            }
            if (!action.equals("confirm") || form == null || form == DateForm.NOT_INTERPRETED) {
                throw new RuleViolationException("Choose how the date is to be read.");
            }
            PointForm first = new PointForm(year1, dual1, month1, day1, modifier1, Boolean.TRUE.equals(uncertain1));
            PointForm second = new PointForm(year2, dual2, month2, day2, modifier2, Boolean.TRUE.equals(uncertain2));
            return new DateInterpretation(form, calendar == null ? CalendarSystem.UNSPECIFIED : calendar,
                    yearStart == null ? YearStart.UNSPECIFIED : yearStart, used(first, form.hasFirstPoint()) ? first.point() : null,
                    used(second, form.hasSecondPoint()) ? second.point() : null);
        }

        private static boolean used(PointForm p, boolean wanted) {
            return wanted || p.year() != null || p.dualYear() != null || p.month() != null || p.day() != null || p.uncertain()
                    || p.modifier() != null && p.modifier() != DateModifier.EXACT;
        }

        InterpretationOrigin origin() {
            return Boolean.TRUE.equals(proposed) ? InterpretationOrigin.PARSER_CONFIRMED : InterpretationOrigin.RESEARCHER;
        }
    }

    /** @param owner the path of the Person or Place that the date belongs to, and {@code ownerLabel} what it is called */
    static String show(Actor actor, StoredHistoricalDate d, long version, String owner, String ownerLabel, String title,
                       String path, Model model) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        if (d == null) {
            throw new NotFoundException("The date");
        }
        boolean confirmed = d.interpretedExpression() != null && !d.interpretationStale();
        DateInterpretation proposal = confirmed ? null : DateExpressionParser.propose(d.expression()).orElse(null);
        DateInterpretation shown = proposal != null ? proposal : d.interpretation();
        model.addAttribute("owner", owner);
        model.addAttribute("ownerLabel", ownerLabel);
        model.addAttribute("title", title);
        model.addAttribute("d", DateView.of(d, path));
        model.addAttribute("version", version);
        model.addAttribute("proposal", proposal == null ? null : DateWords.describe(proposal));
        model.addAttribute("i", shown);
        model.addAttribute("coverage", DateWords.coverage(shown));
        model.addAttribute("narrower", DateWords.ifConventionsWereStated(shown));
        model.addAttribute("first", PointForm.of(shown.first()));
        model.addAttribute("second", PointForm.of(shown.second()));
        return "date";
    }
}
