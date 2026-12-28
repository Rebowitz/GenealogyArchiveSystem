package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.HostPlatform;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Whether the process that a recorded native identity ({@code gas-pid/1;...}) names is still there (contract s.5.3, E-1;
 * Gate C increment C12). Only Linux is observed; on Windows, and for anything not established, the answer is
 * {@link State#REFUSE}.
 *
 * <p>An answer other than that needs, before and after the observation, the same trusted view of this host: the designated
 * host identifier, the same boot, and one complete procfs of the initial PID and time namespaces with nothing mounted over
 * what is read ({@link LinuxOwnProcess}). Within a boot, only ENOENT of the PID's own entry, seen twice, is absence.
 *
 * <p><b>Development only (D4-51).</b> Nothing in the product calls this, P1 and OD-8 are not qualified, and an answer says
 * nothing about storage requests or database sessions that the process left behind.
 */
public final class FormerProcess {

    public enum State {
        /** The recorded process is there; a zombie counts. */
        SAME,
        /** The PID is there with another start time. */
        DIFFERENT,
        /** The PID is authoritatively absent, or the recorded boot has ended. */
        ABSENT,
        /** Not established. */
        REFUSE
    }

    /** @param reason for people; it decides nothing */
    public record Observation(State state, String reason) {
    }

    @FunctionalInterface
    interface HostId {
        String read() throws NotEstablishedException;
    }

    private static final Pattern LINUX = Pattern.compile("gas-pid/1;linux;boot=([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12});"
            + "pid=([1-9][0-9]{0,9});ticks=(0|[1-9][0-9]{0,18})");
    private static final Pattern OWN = Pattern.compile("gas-pid/1;linux;boot=([^;]+);.*");

    private FormerProcess() {
    }

    /**
     * @param recorded       the identity in the token of the former owner
     * @param designatedHost the host identifier in that token; it must be this host's
     */
    public static Observation observe(String recorded, String designatedHost) {
        return switch (HostPlatform.current()) {
            case LINUX -> observe(LinuxOwnProcess.HOST, ProcessHandle.current().pid(), HostIdentifier::read, recorded,
                    designatedHost);
            case WINDOWS, OTHER -> refuse("processes of this platform are not observed for a reclaim");
        };
    }

    static Observation observe(LinuxOwnProcess.Procfs host, long ownPid, HostId hostId, String recorded, String designatedHost) {
        Matcher former = recorded == null ? null : LINUX.matcher(recorded);
        if (former == null || !former.matches()) {
            return refuse("no supported Linux process identity is recorded");
        }
        String process = "/proc/" + former.group(2);
        try {
            Context before = context(host, ownPid, hostId, process);
            if (!before.hostId().equals(designatedHost)) {
                return refuse("this is not the designated host of the recorded process");
            }
            Observation seen;
            if (!before.boot().equals(former.group(1))) {
                seen = new Observation(State.ABSENT, "the boot it was recorded in has ended");
            } else {
                seen = look(host, process, former.group(2), former.group(3), before.procfs());
                if (!look(host, process, former.group(2), former.group(3), before.procfs()).equals(seen)) {
                    return refuse("two observations of the process differ");
                }
            }
            return context(host, ownPid, hostId, process).equals(before) ? seen
                    : refuse("the view of this host changed during the observation");
        } catch (IOException | NotEstablishedException | RuntimeException e) {
            return refuse(e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage()));
        }
    }

    /** What an observation rests on. */
    private record Context(String hostId, String own, String boot, long procfs) {
    }

    private static Context context(LinuxOwnProcess.Procfs host, long ownPid, HostId hostId, String process)
            throws IOException, NotEstablishedException {
        String own = LinuxOwnProcess.identity(host, ownPid);
        Matcher parts = OWN.matcher(own);
        if (!parts.matches()) {
            throw new NotEstablishedException("The own identity is malformed");
        }
        String directory = "/proc/" + ownPid;
        long procfs = LinuxOwnProcess.visibleProcfs(host.text(directory + "/mountinfo"), directory, process);
        return new Context(hostId.read(), own, parts.group(1), procfs);
    }

    private static Observation look(LinuxOwnProcess.Procfs host, String process, String pid, String ticks, long procfs)
            throws IOException, NotEstablishedException {
        long device;
        try {
            device = host.device(process);
        } catch (NoSuchFileException e) {
            return new Observation(State.ABSENT, "there is no process " + pid);
        }
        // From here on a failure is not absence: the entry was there.
        if (device != procfs || host.device(process + "/stat") != procfs) {
            throw new NotEstablishedException(process + " is not on the visible procfs");
        }
        String now = LinuxOwnProcess.startTicks(host.text(process + "/stat"), Long.parseLong(pid));
        return now.equals(ticks) ? new Observation(State.SAME, "process " + pid + " is still there")
                : new Observation(State.DIFFERENT, "process " + pid + " started at another time");
    }

    private static Observation refuse(String reason) {
        return new Observation(State.REFUSE, reason);
    }
}
