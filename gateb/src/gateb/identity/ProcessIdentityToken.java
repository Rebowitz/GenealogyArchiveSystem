package gateb.identity;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY (D4-40 FP-02, GB-IR-01; owner approval D-1). The versioned, tagged OS-native process identity recorded in
 * an effect-owner token ({@code file_operation.effect_owner_process_identity}, feasibility migration V9007). It never
 * encodes a kernel tick count as a calendar time.
 * <p>
 * Canonical forms (version 1; exactly one textual form per identity, so equality is string equality):
 * <ul>
 *   <li>{@code gas-pid/1;linux;boot=<boot UUID, lowercase>;pid=<pid>;ticks=<starttime>} — the boot identity of
 *       {@code /proc/sys/kernel/random/boot_id}, the PID in the initial PID namespace, and field 22 of
 *       {@code /proc/<pid>/stat} (clock ticks since that boot; never recomputed from the wall clock);</li>
 *   <li>{@code gas-pid/1;windows;pid=<pid>;created=<FILETIME>} — the process creation time read with
 *       {@code GetProcessTimes} on a handle to the opened process (100 ns units since 1601-01-01 UTC; set once by
 *       the kernel at creation).</li>
 * </ul>
 * Decimal numbers carry no sign and no leading zeros. The host binding is the token's separate
 * {@code effect_owner_host} (the modeled host identity, V-H); this representation adds the boot binding on Linux.
 * <p>
 * Parsing is strict. A string that is not exactly a canonical version-1 form is {@link Unsupported} (another version,
 * another platform tag) or {@link Malformed}; neither may ever authorize reclamation. A token row whose identity is
 * NULL was written before the versioned representation (legacy, {@code effect_owner_started_at} only): it is never
 * reinterpreted as a native identity (see {@code OsProcessIdentity#classify}).
 */
public sealed interface ProcessIdentityToken permits ProcessIdentityToken.Linux, ProcessIdentityToken.Windows {

    String VERSION_TAG = "gas-pid/1";

    long pid();

    String canonical();

    record Linux(String bootId, long pid, long ticks) implements ProcessIdentityToken {
        public Linux {
            if (!BOOT_ID.matcher(bootId).matches() || pid <= 0 || ticks < 0) {
                throw new IllegalArgumentException("invalid Linux process identity");
            }
        }

        @Override
        public String canonical() {
            return VERSION_TAG + ";linux;boot=" + bootId + ";pid=" + pid + ";ticks=" + ticks;
        }
    }

    record Windows(long pid, long created) implements ProcessIdentityToken {
        public Windows {
            if (pid <= 0 || created <= 0) {
                throw new IllegalArgumentException("invalid Windows process identity");
            }
        }

        @Override
        public String canonical() {
            return VERSION_TAG + ";windows;pid=" + pid + ";created=" + created;
        }
    }

    /** Result of parsing a recorded identity. */
    sealed interface Parsed permits Valid, Unsupported, Malformed, Legacy {
    }

    record Valid(ProcessIdentityToken token) implements Parsed {
    }

    /** Another version or platform tag: not interpretable by this mechanism (never reclaim). */
    record Unsupported(String reason) implements Parsed {
    }

    /** Not a canonical identity (never reclaim). */
    record Malformed(String reason) implements Parsed {
    }

    /** No versioned identity recorded: a pre-V9007 token (never reinterpreted, never reclaim). */
    record Legacy(String reason) implements Parsed {
    }

    Pattern BOOT_ID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    String NUM = "(0|[1-9][0-9]{0,18})";
    Pattern LINUX = Pattern.compile("gas-pid/1;linux;boot=([0-9a-f-]{36});pid=" + NUM + ";ticks=" + NUM);
    Pattern WINDOWS = Pattern.compile("gas-pid/1;windows;pid=" + NUM + ";created=" + NUM);

    static Parsed parse(String recorded) {
        if (recorded == null) {
            return new Legacy("no versioned process identity recorded (token written before the versioned representation)");
        }
        if (!recorded.startsWith(VERSION_TAG + ";")) {
            return recorded.startsWith("gas-pid/") ? new Unsupported("unsupported identity version: " + head(recorded))
                    : new Malformed("not a versioned process identity: " + head(recorded));
        }
        try {
            Matcher m = LINUX.matcher(recorded);
            if (m.matches()) {
                return valid(new Linux(m.group(1), Long.parseLong(m.group(2)), Long.parseLong(m.group(3))), recorded);
            }
            m = WINDOWS.matcher(recorded);
            if (m.matches()) {
                return valid(new Windows(Long.parseLong(m.group(1)), Long.parseLong(m.group(2))), recorded);
            }
        } catch (IllegalArgumentException e) { // NumberFormatException included (out of range)
            return new Malformed("invalid identity value: " + head(recorded));
        }
        String platform = recorded.substring(VERSION_TAG.length() + 1).split(";", 2)[0];
        return platform.equals("linux") || platform.equals("windows") ? new Malformed("not canonical: " + head(recorded))
                : new Unsupported("unsupported platform tag " + platform);
    }

    private static Parsed valid(ProcessIdentityToken t, String recorded) {
        return t.canonical().equals(recorded) ? new Valid(t) : new Malformed("not canonical: " + head(recorded));
    }

    private static String head(String s) {
        return s.length() > 120 ? s.substring(0, 120) + "..." : s;
    }
}
