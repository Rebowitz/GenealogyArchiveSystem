package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.HostPlatform;

import java.time.Instant;

/**
 * The running JVM's own identity in the canonical native form of contract s.5.3 ({@code gas-pid/1;...}). It only ever
 * describes this process: there is no way to ask about another one, so nothing here can support a reclaim.
 *
 * <p><b>Development only (D4-51).</b> P1 is not passed on every platform, no product code calls this, and the captured
 * text is not an owner identity until an activation step, not implemented, makes it one.
 *
 * @param identity  the canonical versioned identity
 * @param startedAt attribution only
 */
public record OwnProcess(String identity, long pid, Instant startedAt) {

    /** 1601-01-01 to 1970-01-01, in milliseconds. */
    private static final long FILETIME_EPOCH_MILLIS = 11_644_473_600_000L;
    private static final long FILETIME_PER_MILLI = 10_000;

    /** @throws NotEstablishedException if any part is unavailable, malformed or contradictory */
    public static OwnProcess capture() throws NotEstablishedException {
        ProcessHandle self = ProcessHandle.current();
        long pid = self.pid();
        Instant started = self.info().startInstant()
                .orElseThrow(() -> new NotEstablishedException("The JVM does not report its own start"));
        String identity = switch (HostPlatform.current()) {
            case LINUX -> LinuxOwnProcess.identity(LinuxOwnProcess.HOST, pid);
            case WINDOWS -> windowsIdentity(pid, started, WindowsNativeQuery.creationTime(pid));
            case OTHER -> throw new NotEstablishedException("Unsupported host platform");
        };
        return new OwnProcess(identity, pid, started);
    }

    /**
     * The helper's reading has the full precision, the JVM's own reading of the same system value has milliseconds. They
     * must agree, so a reading of another process, or a wrongly converted one, is not accepted.
     */
    static String windowsIdentity(long pid, Instant started, WindowsNativeQuery.Answer answer) throws NotEstablishedException {
        if (!answer.subject().equals(Long.toString(pid)) || !answer.value().matches("[1-9][0-9]{0,18}")) {
            throw new NotEstablishedException("The answer does not give this process's creation time");
        }
        long created;
        try {
            created = Long.parseLong(answer.value());
        } catch (NumberFormatException e) {
            throw new NotEstablishedException("The creation time is out of range", e);
        }
        if (created / FILETIME_PER_MILLI - FILETIME_EPOCH_MILLIS != started.toEpochMilli()) {
            throw new NotEstablishedException("The creation time contradicts the JVM's own start time");
        }
        return "gas-pid/1;windows;pid=" + pid + ";created=" + created;
    }
}
