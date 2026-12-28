package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.installation.FormerProcess.Observation;
import org.genealogyarchive.platform.installation.FormerProcess.State;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Gate C increment C12: the Linux observation of a recorded former process (contract s.5.3, E-1), over a synthetic procfs. */
class FormerProcessTest {

    private static final String HOST = "synthetic-test-host";
    private static final String BOOT = "01234567-89ab-cdef-0123-456789abcdef";
    private static final String ENDED = "11234567-89ab-cdef-0123-456789abcdef";
    private static final String BOOT_ID = "/proc/sys/kernel/random/boot_id";
    private static final String MOUNTS = "22 1 8:1 / / rw - ext4 /dev/sda1 rw\n24 22 0:21 / /proc rw - proc proc rw\n";
    private static final String FORMER = "gas-pid/1;linux;boot=" + BOOT + ";pid=3131;ticks=123456";

    private final Map<String, Object> texts = new HashMap<>();
    private final Map<String, String> links = new HashMap<>();
    private final Map<String, Object> devices = new HashMap<>();
    private final Map<String, Integer> reads = new HashMap<>();
    private String hostId = HOST;
    /** Runs before the given numbered read of a path, counted from 1. */
    private final Map<String, Runnable> at = new HashMap<>();

    private final LinuxOwnProcess.Procfs procfs = new LinuxOwnProcess.Procfs() {
        @Override
        public String text(String path) throws IOException {
            return (String) found("text", path, texts.get(path));
        }

        @Override
        public String link(String path) throws IOException {
            return (String) found("link", path, links.get(path));
        }

        @Override
        public long device(String path) throws IOException {
            count("device", path);
            Object d = devices.get(path);
            if (d instanceof IOException e) {
                throw e;
            }
            if (d == null && path.startsWith("/proc/3131") && !texts.containsKey("/proc/3131/stat")) {
                throw new NoSuchFileException(path);
            }
            return d == null ? 21L : (Long) d;
        }

        private void count(String kind, String path) {
            int n = reads.merge(kind + " " + path, 1, Integer::sum);
            Runnable r = at.get(kind + " " + path + " " + n);
            if (r != null) {
                r.run();
            }
        }

        private Object found(String kind, String path, Object before) throws IOException {
            count(kind, path);
            Object value = kind.equals("text") ? texts.get(path) : links.get(path);
            if (value instanceof IOException e) {
                throw e;
            }
            if (value == null) {
                throw new NoSuchFileException(path);
            }
            return value;
        }
    };

    @BeforeEach
    void ordinaryHost() {
        links.put("/proc/self", "4242");
        links.put("/proc/4242/ns/pid", "pid:[4026531836]");
        links.put("/proc/4242/ns/time", "time:[4026531834]");
        texts.put("/proc/4242/status", "Name:\tjava\nNSpid:\t4242\n");
        texts.put("/proc/4242/mountinfo", MOUNTS);
        texts.put("/proc/4242/stat", stat(4242, "S", "987654"));
        texts.put(BOOT_ID, BOOT + "\n");
        texts.put("/proc/3131/stat", stat(3131, "S", "123456"));
    }

    private static String stat(int pid, String state, String ticks) {
        StringBuilder s = new StringBuilder(pid + " (a) b) " + state);
        for (int field = 4; field < 22; field++) {
            s.append(' ').append(field);
        }
        return s + " " + ticks + " 23 24\n";
    }

    private State observe(String recorded) {
        reads.clear();
        Observation o = FormerProcess.observe(procfs, 4242, () -> hostId, recorded, HOST);
        assertThat(o.reason()).isNotBlank();
        return o.state();
    }

    private State observe() {
        return observe(FORMER);
    }

    @ParameterizedTest
    @CsvSource({"S,123456,SAME", "Z,123456,SAME", "S,123457,DIFFERENT", "S,0,DIFFERENT"})
    void c12_e1_anEntryIsComparedByItsStart(String state, String ticks, State expected) {
        texts.put("/proc/3131/stat", stat(3131, state, ticks));
        assertThat(observe()).isEqualTo(expected);
    }

    @Test
    void c12_e1_onlyAMissingEntryIsAbsence() {
        texts.remove("/proc/3131/stat");
        assertThat(observe()).isEqualTo(State.ABSENT);
        devices.put("/proc/3131", new AccessDeniedException("/proc/3131"));
        assertThat(observe()).as("not readable").isEqualTo(State.REFUSE);
        devices.put("/proc/3131", new IOException("ESRCH"));
        assertThat(observe()).as("another error").isEqualTo(State.REFUSE);
        devices.put("/proc/3131", 21L);
        assertThat(observe()).as("the entry is there, its stat is not").isEqualTo(State.REFUSE);
    }

    @Test
    void c12_e1_anEndedBootOnTheSameHostIsAbsence() {
        assertThat(observe(FORMER.replace(BOOT, ENDED))).as("whatever has its PID now").isEqualTo(State.ABSENT);
        hostId = "another-synthetic-host";
        assertThat(observe(FORMER.replace(BOOT, ENDED))).isEqualTo(State.REFUSE);
        assertThat(observe()).isEqualTo(State.REFUSE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "gas-pid/1;windows;pid=3131;created=134112345678901234", "gas-pid/2;linux;boot=" + BOOT + ";pid=3131;ticks=1",
            "gas-pid/1;linux;boot=" + BOOT + ";pid=0;ticks=1", "gas-pid/1;linux;boot=" + BOOT + ";pid=03131;ticks=1",
            "gas-pid/1;linux;boot=" + BOOT + ";pid=3131;ticks=01", "gas-pid/1;linux;boot=" + BOOT + ";pid=3131;ticks=1\n",
            "gas-pid/1;linux;boot=" + BOOT + ";pid=3131/../1;ticks=1", "gas-pid/1;linux;boot=;pid=3131;ticks=1", "3131"})
    void c12_e1_anUnsupportedIdentityRefuses(String recorded) {
        texts.remove("/proc/3131/stat");
        assertThat(observe(recorded)).isEqualTo(State.REFUSE);
        assertThat(observe(null)).isEqualTo(State.REFUSE);
    }

    /** Each would otherwise show the entry as missing, which is not absence. */
    @ParameterizedTest
    @CsvSource({"/proc/self, 1", "/proc/4242/ns/pid, pid:[4026532000]", "/proc/4242/ns/time, time:[4026532001]"})
    void c12_e1_anotherViewRefuses(String link, String target) {
        texts.remove("/proc/3131/stat");
        links.put(link, target);
        assertThat(observe()).isEqualTo(State.REFUSE);
        links.remove("/proc/4242/ns/time");
        links.put("/proc/self", "4242");
        links.put("/proc/4242/ns/pid", "pid:[4026531836]");
        assertThat(observe()).as("a kernel without time namespaces").isEqualTo(State.ABSENT);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "22 1 8:1 / / rw - ext4 /dev/sda1 rw\n24 22 0:21 / /proc rw - proc proc rw,hidepid=2\n",
            "22 1 8:1 / / rw - ext4 /dev/sda1 rw\n24 22 0:21 / /proc rw - proc proc rw,subset=pid\n",
            MOUNTS + "25 24 0:50 / /proc rw - proc proc rw\n",
            MOUNTS + "31 24 0:60 / /proc/3131 rw - tmpfs tmpfs rw\n",
            MOUNTS + "31 24 0:60 / /proc/3131/stat rw - tmpfs tmpfs rw\n",
            MOUNTS + "31 24 0:60 / " + BOOT_ID + " rw - tmpfs tmpfs rw\n",
            "22 1 8:1 / / rw - ext4 /dev/sda1 rw\n"})
    void c12_e1_aHiddenStackedOrSubstitutedProcfsRefuses(String mountinfo) {
        texts.remove("/proc/3131/stat");
        texts.put("/proc/4242/mountinfo", mountinfo);
        assertThat(observe()).isEqualTo(State.REFUSE);
    }

    @Test
    void c12_e1_anEntryOnAnotherFilesystemRefuses() {
        devices.put("/proc/3131", 99L);
        assertThat(observe()).isEqualTo(State.REFUSE);
        devices.remove("/proc/3131");
        devices.put("/proc/3131/stat", 99L);
        assertThat(observe()).isEqualTo(State.REFUSE);
    }

    /** What the answer rests on must still hold after it was obtained. */
    @Test
    void c12_e1_aChangeDuringTheObservationRefuses() {
        texts.remove("/proc/3131/stat");
        at.put("device /proc/3131 2", () -> texts.put("/proc/4242/mountinfo", MOUNTS.replace("rw\n24", "rw\n23 22 0:9 / /mnt rw - proc proc rw\n24")
                .replace("proc proc rw\n", "proc proc rw,hidepid=1\n")));
        assertThat(observe()).as("the mounts").isEqualTo(State.REFUSE);
        texts.put("/proc/4242/mountinfo", MOUNTS);
        at.put("device /proc/3131 2", () -> texts.put(BOOT_ID, ENDED));
        assertThat(observe()).as("the boot").isEqualTo(State.REFUSE);
        texts.put(BOOT_ID, BOOT);
        at.put("device /proc/3131 2", () -> hostId = "another-synthetic-host");
        assertThat(observe()).as("the host").isEqualTo(State.REFUSE);
        hostId = HOST;
        at.put("device /proc/3131 2", () -> texts.put("/proc/3131/stat", stat(3131, "S", "999999")));
        assertThat(observe()).as("the PID was taken in between").isEqualTo(State.REFUSE);
        at.clear();
        assertThat(observe()).isEqualTo(State.DIFFERENT);
    }

    @Test
    void c12_e1_anUnestablishedHostRefuses() {
        texts.remove("/proc/3131/stat");
        assertThat(FormerProcess.observe(procfs, 4242, () -> {
            throw new NotEstablishedException("synthetic");
        }, FORMER, HOST).state()).isEqualTo(State.REFUSE);
    }

    /** On Windows, and with a host that is not the designated one, the only answer is that nothing is established. */
    @Test
    void c12_e1_thePublicObservationRefusesHere() throws Exception {
        String own = OwnProcess.capture().identity();
        assertThat(FormerProcess.observe(own, "not-this-host").state()).isEqualTo(State.REFUSE);
        if (HostPlatform.current() == HostPlatform.WINDOWS) {
            assertThat(FormerProcess.observe(own, HostIdentifier.read()).state()).isEqualTo(State.REFUSE);
            assertThat(FormerProcess.observe(FORMER, HostIdentifier.read()).state()).isEqualTo(State.REFUSE);
        }
    }

    /**
     * The real host, with a process that ends by itself: seen and then gone on Linux, refused in both cases on Windows. A
     * development test, not a qualification of the platform (P1, OD-8).
     */
    @Test
    void c12_e1_aRealProcessIsSeenAndThenGoneOnLinuxOnly() throws Exception {
        if (HostPlatform.current() == HostPlatform.WINDOWS) {
            Process child = new ProcessBuilder("cmd", "/c", "more").redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            String recorded = OwnProcess.capture().identity().replaceAll("pid=[0-9]+", "pid=" + child.pid());
            assertThat(FormerProcess.observe(recorded, HostIdentifier.read()).state()).isEqualTo(State.REFUSE);
            child.getOutputStream().close(); // the end of its input ends it
            assertThat(child.waitFor(30, TimeUnit.SECONDS)).isTrue();
            assertThat(FormerProcess.observe(recorded, HostIdentifier.read()).state()).isEqualTo(State.REFUSE);
            return;
        }
        long me = ProcessHandle.current().pid();
        String own = LinuxOwnProcess.identity(LinuxOwnProcess.HOST, me);
        assertThat(real(own).state()).isEqualTo(State.SAME);
        assertThat(real(own.replaceAll("ticks=.*", "ticks=1")).state()).isEqualTo(State.DIFFERENT);
        Process child = new ProcessBuilder("cat").start();
        long pid = child.pid();
        String ticks = LinuxOwnProcess.startTicks(LinuxOwnProcess.HOST.text("/proc/" + pid + "/stat"), pid);
        String recorded = own.replaceAll("pid=[0-9]+;ticks=.*", "pid=" + pid + ";ticks=" + ticks);
        assertThat(real(recorded).state()).isEqualTo(State.SAME);
        child.getOutputStream().close(); // the end of its input ends it
        assertThat(child.waitFor(30, TimeUnit.SECONDS)).isTrue();
        assertThat(real(recorded).state()).isIn(State.ABSENT, State.DIFFERENT);
    }

    private static Observation real(String recorded) {
        return FormerProcess.observe(LinuxOwnProcess.HOST, ProcessHandle.current().pid(), () -> HOST, recorded, HOST);
    }
}
