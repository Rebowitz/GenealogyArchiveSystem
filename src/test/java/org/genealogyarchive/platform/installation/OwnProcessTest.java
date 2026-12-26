package org.genealogyarchive.platform.installation;

import org.genealogyarchive.data.ownership.ProcessIdentity;
import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.installation.WindowsNativeQuery.Answer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gate C increment C5: strict capture of this process's own native identity (contract s.5.3). */
class OwnProcessTest {

    @Test
    void c5_process_thisProcessHasOneCanonicalNativeIdentity() throws Exception {
        OwnProcess own = OwnProcess.capture();
        ProcessIdentity parsed = ProcessIdentity.parse(own.identity());
        assertThat(parsed.toString()).isEqualTo(own.identity());
        assertThat(parsed.pid()).isEqualTo(own.pid()).isEqualTo(ProcessHandle.current().pid());
        assertThat(parsed.platform().name()).isEqualTo(HostPlatform.current().name());
        assertThat(OwnProcess.capture()).as("same identity again").isEqualTo(own);
    }

    // ---- Windows: helper reading against the JVM's own ----------------------------------------------------------------

    private static final long CREATED = 134112345678901234L;
    private static final Instant STARTED = Instant.ofEpochMilli(CREATED / 10_000 - 11_644_473_600_000L);

    @Test
    void c5_process_windowsKeepsTheFullPrecisionOfAnAgreeingReading() throws Exception {
        assertThat(OwnProcess.windowsIdentity(4242, STARTED, new Answer("4242", Long.toString(CREATED))))
                .isEqualTo("gas-pid/1;windows;pid=4242;created=" + CREATED);
    }

    @ParameterizedTest
    @CsvSource({
            "4243, 134112345678901234",             // another process
            "4242, 134112345678911234",             // one millisecond later
            "4242, 134112381678901234",             // one hour later: a wrong time conversion
            "4242, 0", "4242, -1", "4242, 9999999999999999999", "4242, 134112345678901234x", "4242, ''"})
    void c5_process_windowsRefusesAnyOtherReading(String subject, String value) {
        assertThatThrownBy(() -> OwnProcess.windowsIdentity(4242, STARTED, new Answer(subject, value)))
                .isInstanceOf(NotEstablishedException.class);
    }

    // ---- Linux: synthetic procfs ----------------------------------------------------------------------------------------

    private static final String BOOT = "01234567-89ab-cdef-0123-456789abcdef";
    private static final String BOOT_ID = "/proc/sys/kernel/random/boot_id";
    private static final String ROOT_MOUNT = "22 1 8:1 / / rw,relatime shared:1 - ext4 /dev/sda1 rw\n";
    private static final String PROC_MOUNT = "24 22 0:21 / /proc rw,nosuid shared:13 - proc proc rw\n";
    private static final String BINFMT = "30 24 0:33 / /proc/sys/fs/binfmt_misc rw shared:14 - autofs systemd-1 rw\n";

    private final Map<String, String> texts = new HashMap<>();
    private final Map<String, String> links = new HashMap<>();
    private final Map<String, Long> devices = new HashMap<>();

    private final LinuxOwnProcess.Procfs procfs = new LinuxOwnProcess.Procfs() {
        @Override
        public String text(String path) throws IOException {
            return found(texts.get(path), path);
        }

        @Override
        public String link(String path) throws IOException {
            return found(links.get(path), path);
        }

        @Override
        public long device(String path) throws IOException {
            return found(devices.getOrDefault(path, 21L), path);
        }

        private <T> T found(T value, String path) throws IOException {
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
        texts.put("/proc/4242/status", "Name:\tjava\nNSpid:\t4242\n");
        texts.put("/proc/4242/mountinfo", ROOT_MOUNT + PROC_MOUNT + BINFMT);
        texts.put(BOOT_ID, BOOT + "\n");
        stat("4242 (java) S", "987654");
    }

    /** Fields 4 to 21 are numbered, so that a reading of a neighbouring field shows. */
    private void stat(String start, String ticks) {
        StringBuilder s = new StringBuilder(start);
        for (int field = 4; field < 22; field++) {
            s.append(' ').append(field);
        }
        texts.put("/proc/4242/stat", s + " " + ticks + " 23 24\n");
    }

    private void assertRefused() {
        assertThatThrownBy(() -> LinuxOwnProcess.identity(procfs, 4242)).isInstanceOf(NotEstablishedException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"4242 (java) S", "4242 (a) S 1 (b) c) S"})
    void c5_process_linuxReadsBootPidAndStartTicks(String start) throws Exception {
        stat(start, "987654");
        assertThat(LinuxOwnProcess.identity(procfs, 4242))
                .isEqualTo("gas-pid/1;linux;boot=" + BOOT + ";pid=4242;ticks=987654");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/proc/4242/status", "/proc/4242/mountinfo", "/proc/4242/stat", BOOT_ID})
    void c5_process_linuxRefusesAMissingOrEmptySource(String path) {
        String before = texts.put(path, "");
        assertRefused();
        texts.remove(path);
        assertRefused();
        texts.put(path, before);
        devices.put(path, 99L);
        assertRefused();
    }

    @ParameterizedTest
    @CsvSource({"/proc/self, 1", "/proc/self,", "/proc/4242/ns/pid, pid:[4026532000]", "/proc/4242/ns/pid,"})
    void c5_process_linuxRefusesAnotherPidView(String link, String target) {
        if (target == null) {
            links.remove(link);
        } else {
            links.put(link, target);
        }
        assertRefused();
    }

    @ParameterizedTest
    @ValueSource(strings = {"NSpid:\t9000\t4242\n", "NSpid:\t9000\n", "NSpid:\t4242\nNSpid:\t4242\n", "Name:\tjava\n"})
    void c5_process_linuxRefusesANestedOrContradictoryPid(String status) {
        texts.put("/proc/4242/status", status);
        assertRefused();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            ROOT_MOUNT,                                                                   // no /proc
            ROOT_MOUNT + PROC_MOUNT + "25 24 0:50 / /proc rw - proc proc rw\n",           // stacked
            ROOT_MOUNT + "24 22 0:21 / /proc rw - tmpfs tmpfs rw\n",                      // substituted
            ROOT_MOUNT + "24 22 0:21 /1 /proc rw - proc proc rw\n",                       // part of a procfs
            ROOT_MOUNT + "24 22 0:22 / /proc rw - proc proc rw\n",                        // not the one the files are on
            ROOT_MOUNT + "24 22 0:21 / /proc rw - proc proc rw,hidepid=2\n",
            ROOT_MOUNT + "24 22 0:21 / /proc rw - proc proc rw,hidepid=invisible\n",
            ROOT_MOUNT + "24 22 0:21 / /proc rw - proc proc rw,subset=pid\n",
            ROOT_MOUNT + PROC_MOUNT + "31 24 0:60 / /proc/sys rw - tmpfs tmpfs rw\n",
            ROOT_MOUNT + PROC_MOUNT + "31 24 0:60 / /proc/sys/kernel/random/boot_id rw - tmpfs tmpfs rw\n",
            ROOT_MOUNT + PROC_MOUNT + "31 24 0:60 / /proc/4242/stat rw - tmpfs tmpfs rw\n",
            ROOT_MOUNT + PROC_MOUNT + "31 24 0:60 / /proc/4242 rw - tmpfs tmpfs rw\n",
            ROOT_MOUNT + PROC_MOUNT + "malformed\n"})
    void c5_process_linuxRefusesAnAmbiguousHiddenOrSubstitutedProcfs(String mountinfo) {
        texts.put("/proc/4242/mountinfo", mountinfo);
        assertRefused();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0123456789abcdef0123456789abcdef", "01234567-89AB-cdef-0123-456789abcdef", BOOT + "\n" + BOOT})
    void c5_process_linuxRefusesAMalformedBootIdentity(String boot) {
        texts.put(BOOT_ID, boot);
        assertRefused();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-1", "0987", "12x", "1234567890123456789"})
    void c5_process_linuxRefusesMalformedTicksOrAnotherProcess(String ticks) {
        stat("4242 (java) S", ticks);
        assertRefused();
        stat("4243 (java) S", "987654");
        assertRefused();
        texts.put("/proc/4242/stat", "4242 (java) S 1 2 3");
        assertRefused();
    }

    @Test
    void c5_process_linuxDeviceNumbersUseTheKernelEncoding() {
        assertThat(LinuxOwnProcess.device(0, 21)).isEqualTo(21);
        assertThat(LinuxOwnProcess.device(8, 1)).isEqualTo(0x801);
        assertThat(LinuxOwnProcess.device(0, 300)).isEqualTo(0x10002c);
        assertThat(LinuxOwnProcess.device(0x1234, 0)).isEqualTo(0x100000023400L);
    }
}
