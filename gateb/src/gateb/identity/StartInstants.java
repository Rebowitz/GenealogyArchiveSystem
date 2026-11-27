package gateb.identity;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * TEST-ONLY. Canonicalisation of an OS process start instant for storage in {@code effect_owner_started_at}
 * (PostgreSQL {@code timestamptz}, microsecond resolution; contract §5.3, §5.4; plan §5.1 test point 4).
 * The rule under test: truncate toward the past to whole microseconds. Windows sources are 100 ns, Linux
 * sources clock ticks (usually 10 ms), so truncation is exact for Linux and loses only sub-microsecond digits
 * on Windows. P1 decides whether this rule can make a live writer look like a different process.
 */
public final class StartInstants {

    private StartInstants() {
    }

    public static Instant canonical(Instant osStart) {
        return osStart.truncatedTo(ChronoUnit.MICROS);
    }

    /** Microseconds since the epoch, the exact value PostgreSQL stores. */
    public static long epochMicros(Instant canonical) {
        if (!canonical.equals(canonical(canonical))) {
            throw new IllegalArgumentException("not canonical: " + canonical);
        }
        return Math.addExact(Math.multiplyExact(canonical.getEpochSecond(), 1_000_000L), canonical.getNano() / 1_000);
    }
}
