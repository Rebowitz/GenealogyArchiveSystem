package org.genealogyarchive.dates;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** A reading in words says what was recorded, and no more (plan s.7, item 7; D4-25, D4-28). */
class DateWordsTest {

    private static final String OPEN = ", calendar not stated, start of the year not stated)";

    private static String words(String expression) {
        return DateWords.describe(DateExpressionParser.propose(expression).orElseThrow());
    }

    @Test
    void eachFormAndPrecisionIsTold() {
        assertThat(words("abt March 1847")).isEqualTo("about March 1847 (month precision" + OPEN);
        assertThat(words("1847")).isEqualTo("1847 (year precision" + OPEN);
        assertThat(words("12 Mar 1847")).isEqualTo("12 March 1847 (day precision" + OPEN);
        assertThat(words("bef 1847")).startsWith("before 1847 (");
        assertThat(words("aft 1847")).startsWith("after 1847 (");
        assertThat(words("1847?")).startsWith("1847 (uncertain) (");
        assertThat(DateWords.describe(DateInterpretation.of(DateForm.BETWEEN, DatePoint.month(1845, 3), DatePoint.year(1849))))
                .isEqualTo("between March 1845 and 1849 (month and year precision" + OPEN);
        assertThat(DateWords.describe(DateInterpretation.of(DateForm.FROM_TO, DatePoint.year(1845), DatePoint.year(1849)))).startsWith("from 1845 to 1849 (");
        assertThat(DateWords.describe(DateInterpretation.of(DateForm.FROM, DatePoint.year(1845)))).startsWith("from 1845 (");
        assertThat(DateWords.describe(DateInterpretation.of(DateForm.TO, DatePoint.year(1845)))).startsWith("until 1845 (");
        assertThat(DateWords.describe(DateInterpretation.UNKNOWN)).isEqualTo("the source states that the date is unknown");
        assertThat(DateWords.describe(DateInterpretation.NOT_INTERPRETED)).isNull();
    }

    @Test
    void statedConventionsAndADualYearAreTold() {
        DateInterpretation d = new DateInterpretation(DateForm.POINT, CalendarSystem.JULIAN, YearStart.MARCH_25,
                new DatePoint(1720, 2, 12, DateModifier.EXACT, false, 1721), null);
        assertThat(DateWords.describe(d)).isEqualTo("12 February 1720/1721 (day precision, Julian calendar, year begins 25 March)");
        // 12 February 1721 in the Julian calendar.
        assertThat(DateWords.coverage(d)).isEqualTo("from 23 February 1721 to 23 February 1721, counted in the Gregorian calendar");
        assertThat(DateWords.ifConventionsWereStated(d)).as("nothing is left open").isEmpty();
    }

    @Test
    void openConventionsWidenTheDaysCovered_andStatingThemWouldNarrowThem() {
        DateInterpretation d = DateInterpretation.of(DateForm.POINT, DatePoint.year(1847));
        assertThat(DateWords.coverage(d)).isEqualTo("from 1 January 1847 to 5 April 1848, counted in the Gregorian calendar");
        assertThat(DateWords.ifConventionsWereStated(d)).containsExactly(
                Map.entry("Gregorian calendar, year beginning 1 January", "from 1 January 1847 to 31 December 1847, counted in the Gregorian calendar"),
                Map.entry("Gregorian calendar, year beginning 25 March", "from 25 March 1847 to 24 March 1848, counted in the Gregorian calendar"),
                Map.entry("Julian calendar, year beginning 1 January", "from 13 January 1847 to 12 January 1848, counted in the Gregorian calendar"),
                Map.entry("Julian calendar, year beginning 25 March", "from 6 April 1847 to 5 April 1848, counted in the Gregorian calendar"));
    }

    @Test
    void openEndsStayOpen() {
        assertThat(DateWords.coverage(DateInterpretation.of(DateForm.AFTER, DatePoint.year(1847)))).startsWith("from ").contains(" onward");
        assertThat(DateWords.coverage(DateInterpretation.of(DateForm.BEFORE, DatePoint.year(1847)))).startsWith("any day until ");
        assertThat(DateWords.coverage(DateInterpretation.UNKNOWN)).isNull();
        assertThat(DateWords.ifConventionsWereStated(DateInterpretation.UNKNOWN)).isEmpty();
    }

    /** D-002: the envelope ignores "about" and "?", so its ends must not read as limits of such a date. */
    @Test
    void d002_theDaysOfAnApproximateOrUncertainDateAreNotItsLimits() {
        String outside = " and may lie outside these days";
        assertThat(DateWords.coverage(DateExpressionParser.propose("abt 1847").orElseThrow())).endsWith("the date is only approximate" + outside);
        assertThat(DateWords.coverage(DateExpressionParser.propose("bet abt 1845 and 1849").orElseThrow())).endsWith("approximate" + outside);
        assertThat(DateWords.coverage(DateExpressionParser.propose("1847?").orElseThrow())).endsWith("the date is only uncertain" + outside);
        assertThat(DateWords.coverage(DateExpressionParser.propose("1847").orElseThrow())).doesNotContain(outside);
    }
}
