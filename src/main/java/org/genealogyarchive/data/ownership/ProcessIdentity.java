package org.genealogyarchive.data.ownership;

import java.math.BigInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The versioned OS-native identity of a writer process (Architecture C contract s.5.3, E-1), in its canonical text:
 * <ul>
 *   <li>{@code gas-pid/1;linux;boot=<boot id>;pid=<pid>;ticks=<starttime>}</li>
 *   <li>{@code gas-pid/1;windows;pid=<pid>;created=<FILETIME>}</li>
 * </ul>
 * The canonical text is the only accepted form. Parsing is strict: anything malformed, of another version or of
 * another platform is refused, and never yields a usable identity.
 *
 * <p>This class represents an identity it is given. It observes no process and reads nothing from the host, so a value
 * of this class says nothing about whether any process is running.
 */
public final class ProcessIdentity {

    /** The operating system whose process an identity names. */
    public enum Platform {
        LINUX,
        WINDOWS
    }

    /** The text is not a canonical, supported process identity. */
    public static final class InvalidProcessIdentity extends IllegalArgumentException {
        InvalidProcessIdentity(String message) {
            super(message);
        }
    }

    private static final String NUMBER = "(0|[1-9][0-9]{0,18})";
    private static final Pattern LINUX = Pattern.compile("gas-pid/1;linux;"
            + "boot=[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12};pid=" + NUMBER + ";ticks=" + NUMBER);
    private static final Pattern WINDOWS = Pattern.compile("gas-pid/1;windows;pid=" + NUMBER + ";created=" + NUMBER);
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);
    /** A Linux pid is a positive C int. */
    private static final long LINUX_PID_MAX = Integer.MAX_VALUE;
    /** A Windows process ID is a DWORD. */
    private static final long WINDOWS_PID_MAX = 0xFFFF_FFFFL;

    private final Platform platform;
    private final long pid;
    private final String text;

    private ProcessIdentity(Platform platform, long pid, String text) {
        this.platform = platform;
        this.pid = pid;
        this.text = text;
    }

    /**
     * Parses the canonical text.
     *
     * @throws InvalidProcessIdentity if {@code text} is null (a legacy token without the field) or not canonical
     */
    public static ProcessIdentity parse(String text) {
        if (text == null) {
            throw new InvalidProcessIdentity("No versioned process identity is recorded");
        }
        Matcher linux = LINUX.matcher(text);
        if (linux.matches()) {
            number(linux.group(2), text);
            return new ProcessIdentity(Platform.LINUX, pid(linux.group(1), LINUX_PID_MAX, text), text);
        }
        Matcher windows = WINDOWS.matcher(text);
        if (windows.matches()) {
            if (number(windows.group(2), text) == 0) {
                throw invalid(text);
            }
            return new ProcessIdentity(Platform.WINDOWS, pid(windows.group(1), WINDOWS_PID_MAX, text), text);
        }
        throw invalid(text);
    }

    private static long pid(String digits, long max, String text) {
        long pid = number(digits, text);
        if (pid < 1 || pid > max) {
            throw invalid(text);
        }
        return pid;
    }

    private static long number(String digits, String text) {
        BigInteger n = new BigInteger(digits);
        if (n.compareTo(LONG_MAX) > 0) {
            throw invalid(text);
        }
        return n.longValue();
    }

    private static InvalidProcessIdentity invalid(String text) {
        String shown = text.length() > 200 ? text.substring(0, 200) + "..." : text;
        return new InvalidProcessIdentity("Not a supported canonical process identity: '" + shown + "'");
    }

    public Platform platform() {
        return platform;
    }

    public long pid() {
        return pid;
    }

    /** The canonical text. */
    @Override
    public String toString() {
        return text;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ProcessIdentity p && p.text.equals(text);
    }

    @Override
    public int hashCode() {
        return text.hashCode();
    }
}
