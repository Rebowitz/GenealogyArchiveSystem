package org.genealogyarchive.dates;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.time.temporal.JulianFields;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A confirmed interpretation in words, for pages and Change History. It says exactly what was recorded: the form, the
 * parts present, each qualifier, and whether the calendar and the start of the year were stated. The envelope is not shown
 * as a date: it is for searching.
 */
public final class DateWords {

    private DateWords() {
    }

    /** "between about 1845 and 1849 (year precision, calendar not stated, start of the year not stated)"; null for NOT_INTERPRETED. */
    public static String describe(DateInterpretation d) {
        return switch (d.form()) {
            case NOT_INTERPRETED -> null;
            case UNKNOWN -> "the source states that the date is unknown";
            case POINT -> point(d.first()) + conventions(d);
            case BEFORE -> "before " + point(d.first()) + conventions(d);
            case AFTER -> "after " + point(d.first()) + conventions(d);
            case FROM -> "from " + point(d.first()) + conventions(d);
            case TO -> "until " + point(d.first()) + conventions(d);
            case BETWEEN -> "between " + point(d.first()) + " and " + point(d.second()) + conventions(d);
            case FROM_TO -> "from " + point(d.first()) + " to " + point(d.second()) + conventions(d);
        };
    }

    private static String point(DatePoint p) {
        StringBuilder s = new StringBuilder(switch (p.modifier()) {
            case EXACT -> "";
            case ABOUT -> "about ";
            case ESTIMATED -> "estimated ";
            case CALCULATED -> "calculated ";
        });
        if (p.day() != null) {
            s.append(p.day()).append(' ');
        }
        if (p.month() != null) {
            s.append(Month.of(p.month()).getDisplayName(TextStyle.FULL, Locale.ENGLISH)).append(' ');
        }
        s.append(p.year());
        if (p.dualYear() != null) {
            s.append('/').append(p.dualYear());
        }
        return s.append(p.uncertain() ? " (uncertain)" : "").toString();
    }

    private static String conventions(DateInterpretation d) {
        return " (" + precision(d) + ", " + switch (d.calendar()) {
            case UNSPECIFIED -> "calendar not stated";
            case GREGORIAN -> "Gregorian calendar";
            case JULIAN -> "Julian calendar";
        } + ", " + switch (d.yearStart()) {
            case UNSPECIFIED -> "start of the year not stated";
            case JANUARY_1 -> "year begins 1 January";
            case MARCH_25 -> "year begins 25 March";
        } + ")";
    }

    private static String precision(DateInterpretation d) {
        String first = precision(d.first());
        String second = d.second() == null ? first : precision(d.second());
        return (first.equals(second) ? first : first + " and " + second) + " precision";
    }

    private static String precision(DatePoint p) {
        return p.day() != null ? "day" : p.month() != null ? "month" : "year";
    }

    /**
     * The days that the interpretation can denote (its envelope), in the Gregorian calendar; null if it has none. "About"
     * and "?" never move the envelope (ADR-0012 s.2), so that is said: its ends are no limits of an approximate date.
     */
    public static String coverage(DateInterpretation d) {
        DateEnvelope e = DateEnvelopes.of(d);
        String days = coverage(e);
        return days == null || !(e.approximate() || e.uncertain()) ? days
                : days + "; the date is only " + (e.approximate() ? "approximate" : "uncertain") + " and may lie outside these days";
    }

    private static String coverage(DateEnvelope e) {
        if (e.isNone()) {
            return null;
        }
        return (e.earliestJdn() == null ? "any day" : "from " + gregorian(e.earliestJdn()))
                + (e.latestJdn() == null ? " onward" : (e.earliestJdn() == null ? " until " : " to ") + gregorian(e.latestJdn()))
                + ", counted in the Gregorian calendar";
    }

    /**
     * What the same interpretation would cover if the source stated the conventions that it leaves open (plan s.7, item 7).
     * For information only: no convention is ever chosen here. Conventions under which the date does not exist, or that
     * narrow nothing, are left out.
     */
    public static Map<String, String> ifConventionsWereStated(DateInterpretation d) {
        Map<String, String> out = new LinkedHashMap<>();
        DateEnvelope open = DateEnvelopes.of(d);
        if (open.isNone()) {
            return out;
        }
        for (CalendarSystem c : d.calendar() == CalendarSystem.UNSPECIFIED
                ? List.of(CalendarSystem.GREGORIAN, CalendarSystem.JULIAN) : List.of(d.calendar())) {
            for (YearStart y : d.yearStart() == YearStart.UNSPECIFIED
                    ? List.of(YearStart.JANUARY_1, YearStart.MARCH_25) : List.of(d.yearStart())) {
                DateInterpretation stated = new DateInterpretation(d.form(), c, y, d.first(), d.second());
                if (DateValidation.validate(stated).valid() && !DateEnvelopes.of(stated).equals(open)) {
                    out.put((c == CalendarSystem.JULIAN ? "Julian" : "Gregorian") + " calendar, year beginning "
                            + (y == YearStart.JANUARY_1 ? "1 January" : "25 March"), coverage(stated));
                }
            }
        }
        return out;
    }

    private static String gregorian(long jdn) {
        LocalDate d = LocalDate.EPOCH.with(JulianFields.JULIAN_DAY, jdn);
        return d.getDayOfMonth() + " " + d.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + d.getYear();
    }
}
