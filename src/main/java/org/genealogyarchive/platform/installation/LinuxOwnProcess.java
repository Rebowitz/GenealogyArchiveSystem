package org.genealogyarchive.platform.installation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * This process's boot identity, PID and start ticks from procfs (contract s.5.3). The PID counts only in the initial PID
 * namespace, and procfs counts only if exactly one, complete procfs mount is visible and every file used is on it: a
 * nested namespace, or a stacked, hidden or substituted view, establishes nothing.
 */
final class LinuxOwnProcess {

    /** The host, as far as this class looks at it. Replaced only by tests. */
    interface Procfs {
        String text(String path) throws IOException;

        /** The target of a symbolic link. */
        String link(String path) throws IOException;

        /** The device number of the object itself, not of a link's target. */
        long device(String path) throws IOException;
    }

    static final Procfs HOST = new Procfs() {
        @Override
        public String text(String path) throws IOException {
            return new String(Files.readAllBytes(Path.of(path)), StandardCharsets.ISO_8859_1);
        }

        @Override
        public String link(String path) throws IOException {
            return Files.readSymbolicLink(Path.of(path)).toString();
        }

        @Override
        public long device(String path) throws IOException {
            return ((Number) Files.getAttribute(Path.of(path), "unix:dev", LinkOption.NOFOLLOW_LINKS)).longValue();
        }
    };

    static final String BOOT_ID = "/proc/sys/kernel/random/boot_id";
    /** The initial PID namespace has a fixed inode (PROC_PID_INIT_INO). */
    private static final String INITIAL_PID_NAMESPACE = "pid:[4026531836]";
    /** The initial time namespace (PROC_TIME_INIT_INO). In another one, procfs shifts the start times it shows. */
    private static final String INITIAL_TIME_NAMESPACE = "time:[4026531834]";
    private static final Pattern UUID_TEXT = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final Pattern NUMBER = Pattern.compile("0|[1-9][0-9]{0,17}");

    private LinuxOwnProcess() {
    }

    static String identity(Procfs host, long pid) throws NotEstablishedException {
        try {
            String own = "/proc/" + pid;
            require(host.link("/proc/self").equals(Long.toString(pid)), "/proc belongs to another PID namespace");
            require(host.link(own + "/ns/pid").equals(INITIAL_PID_NAMESPACE), "not in the initial PID namespace");
            List<String> namespacePids = host.text(own + "/status").lines().filter(l -> l.startsWith("NSpid:")).toList();
            require(namespacePids.size() == 1 && namespacePids.get(0).substring(6).strip().equals(Long.toString(pid)),
                    "the PID is not this process's only PID");
            requireInitialTimeNamespace(host, own);
            long procfs = visibleProcfs(host.text(own + "/mountinfo"), own, own);
            for (String used : List.of("/proc", "/proc/self", own, own + "/status", own + "/mountinfo", own + "/stat", BOOT_ID)) {
                require(host.device(used) == procfs, used + " is not on the visible procfs");
            }
            String boot = host.text(BOOT_ID).strip();
            require(UUID_TEXT.matcher(boot).matches(), "the boot identity is malformed");
            return "gas-pid/1;linux;boot=" + boot + ";pid=" + pid + ";ticks=" + startTicks(host.text(own + "/stat"), pid);
        } catch (IOException | RuntimeException e) {
            throw new NotEstablishedException("This process's native identity could not be read", e);
        }
    }

    private static void requireInitialTimeNamespace(Procfs host, String own) throws IOException, NotEstablishedException {
        String namespace;
        try {
            namespace = host.link(own + "/ns/time");
        } catch (NoSuchFileException e) {
            return; // a kernel without time namespaces
        }
        require(namespace.equals(INITIAL_TIME_NAMESPACE), "not in the initial time namespace");
    }

    /** Field 22 of proc_pid_stat(5). The command name, field 2, may contain spaces and parentheses. */
    static String startTicks(String stat, long pid) throws NotEstablishedException {
        int nameEnd = stat.lastIndexOf(')');
        require(stat.startsWith(pid + " (") && nameEnd > 0, "the process status is malformed or another process's");
        String[] fromState = stat.substring(nameEnd + 1).strip().split(" ");
        require(fromState.length > 19 && NUMBER.matcher(fromState[19]).matches(), "the start time is malformed");
        return fromState[19];
    }

    /**
     * The device of the one procfs mount at {@code /proc}, with nothing mounted over the files used.
     *
     * @param observed the directory of the process looked at, which may be another one than {@code own}
     */
    static long visibleProcfs(String mountinfo, String own, String observed) throws NotEstablishedException {
        List<String> used = List.of(own, observed, "/proc/self", BOOT_ID);
        List<Long> found = new ArrayList<>();
        for (String line : mountinfo.split("\n")) {
            // proc_pid_mountinfo(5): id parent major:minor root point options [optional...] - type source super-options
            String[] halves = line.split(" - ", 2);
            String[] mount = halves[0].split(" ");
            String[] type = halves.length == 2 ? halves[1].split(" ") : new String[0];
            require(mount.length >= 6 && type.length >= 3, "the mount table is malformed");
            String point = mount[4];
            if (point.equals("/proc")) {
                require(type[0].equals("proc") && mount[3].equals("/"), "/proc is not a complete procfs");
                for (String option : (mount[5] + "," + type[2]).split(",")) {
                    require(!option.equals("subset=pid") && (!option.startsWith("hidepid=")
                            || option.equals("hidepid=0") || option.equals("hidepid=off")), "/proc hides processes");
                }
                String[] device = mount[2].split(":");
                found.add(device(Long.parseLong(device[0]), Long.parseLong(device[1])));
            } else if (point.startsWith("/proc/")) {
                require(used.stream().noneMatch(u -> u.equals(point) || u.startsWith(point + "/") || point.startsWith(own + "/")
                        || point.startsWith(observed + "/")),
                        "something is mounted over " + point);
            }
        }
        require(found.size() == 1, "there is not exactly one mount at /proc");
        return found.get(0);
    }

    /** The kernel's user-space encoding of a device number. */
    static long device(long major, long minor) {
        return (minor & 0xff) | ((major & 0xfff) << 8) | ((minor & ~0xffL) << 12) | ((major & ~0xfffL) << 32);
    }

    private static void require(boolean condition, String otherwise) throws NotEstablishedException {
        if (!condition) {
            throw new NotEstablishedException("This process's native identity is not established: " + otherwise);
        }
    }
}
