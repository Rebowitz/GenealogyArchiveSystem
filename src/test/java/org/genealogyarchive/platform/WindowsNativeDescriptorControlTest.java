package org.genealogyarchive.platform;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclFileAttributeView;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D4-42 FC-03 (GAS-P4-008; feasibility branch): the two outstanding dedicated controls. Each is a REAL control: the
 * native descriptor is written by the OS ({@code icacls /restore}), and the object is created and renamed on the host's
 * NTFS volume. The decision is the production per-object rule ({@link WindowsTrustedChain#objectProblems}) applied to
 * the production native observation ({@link WindowsSecurityHelper#describe}).
 * <ol>
 *   <li>A native descriptor change whose JDK ACL projection is IDENTICAL. A conditional allow entry (callback ACE,
 *       SDDL {@code XA}) granting BUILTIN\Users modify rights is stored by NTFS but skipped by the JDK projection; the native rule refuses any entry it cannot interpret. The
 *       former Java/native join with its 60 s cache could not distinguish the two descriptors. The native rule must
 *       refuse at once, and admit again at once when the entry is removed.</li>
 *   <li>Replacement of a previously admitted object: the admitted directory is renamed away and a new directory is
 *       created at the same path. Its JDK projection is identical, but its native descriptor is unsafe. The new
 *       object's identity (volume serial and file index) differs, and the decision follows the new object's own
 *       descriptor.</li>
 * </ol>
 * These controls show that each decision is made on a fresh native observation of the actual object. They do NOT, by
 * themselves, exclude every validate-to-use race. That exclusion rests on the verified chain: no untrusted principal
 * holds replacement or creation authority over any component, and trusted administrators are quiescent.
 */
@Tag("windows-host")
@EnabledOnOs(OS.WINDOWS)
class WindowsNativeDescriptorControlTest {

    @TempDir
    Path temp;

    private static final String CONDITIONAL_USERS_MODIFY = "(XA;;0x1301bf;;;BU;(Exists WIN://SYSAPPID))";

    private static String own() {
        return WindowsTrustedChain.ownSid().orElseThrow();
    }

    private static String safe() {
        return "D:PAI(A;OICI;FA;;;" + own() + ")(A;OICI;FA;;;BA)(A;OICI;FA;;;SY)";
    }

    private static String withConditional() {
        return "D:PAI" + CONDITIONAL_USERS_MODIFY + "(A;OICI;FA;;;" + own() + ")(A;OICI;FA;;;BA)(A;OICI;FA;;;SY)";
    }

    /** Writes {@code sddl} as the DACL of {@code dir} with the OS tool (a real native descriptor change). */
    static void restore(Path dir, String sddl) throws Exception {
        Path f = Files.createTempFile(dir.getParent(), "acl", ".txt");
        try {
            Files.write(f, ("﻿" + dir.getFileName() + "\r\n" + sddl + "\r\n").getBytes(StandardCharsets.UTF_16LE));
            Process p = new ProcessBuilder(Path.of(System.getenv("SystemRoot"), "System32", "icacls.exe").toString(),
                    dir.getParent().toString(), "/restore", f.toString()).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(p.waitFor(60, TimeUnit.SECONDS)).isTrue();
            assertThat(p.exitValue()).as("icacls /restore: " + out).isZero();
        } finally {
            Files.deleteIfExists(f);
        }
    }

    private static WindowsSecurityHelper.Observation observe(Path dir) throws IOException {
        return WindowsSecurityHelper.describe(WindowsTrustedChain.powershellCandidate(System.getenv("SystemRoot"),
                System.getenv("windir")), dir, Duration.ofSeconds(30));
    }

    private static List<String> decide(Path dir, WindowsSecurityHelper.Observation o) {
        return WindowsTrustedChain.objectProblems(dir.toString(), o, WindowsTrustedChain.trustedSids(own()),
                WindowsTrustedChain.machineAliases(), WindowsTrustedChain.WRITE_ANY, true);
    }

    private static List<AclEntry> projection(Path dir) throws IOException {
        return Files.getFileAttributeView(dir, AclFileAttributeView.class).getAcl();
    }

    @Test
    void aNativeDescriptorChangeWithAnIdenticalJdkProjectionChangesTheDecisionAtOnce() throws Exception {
        Path dir = Files.createDirectory(temp.resolve("fc03-descriptor"));
        restore(dir, safe());
        var admitted = observe(dir);
        var jdkAdmitted = projection(dir);
        assertThat(decide(dir, admitted)).as("positive control: the safe descriptor is admitted").isEmpty();

        restore(dir, withConditional());
        var changed = observe(dir);
        assertThat(projection(dir)).as("the JDK projection cannot see the change").isEqualTo(jdkAdmitted);
        assertThat(changed.identity()).as("same object").isEqualTo(admitted.identity());
        assertThat(changed.sddl()).as("the native descriptor did change").isNotEqualTo(admitted.sddl()).contains("XA;");
        assertThat(decide(dir, changed)).as("refused on the very next observation (no cache)")
                .anySatisfy(p -> assertThat(p).containsAnyOf("unparseable DACL", "unsupported entry type"));

        restore(dir, safe());
        assertThat(decide(dir, observe(dir))).as("admitted again on the next observation").isEmpty();
    }

    @Test
    void aReplacedPreviouslyAdmittedObjectIsDecidedOnItsOwnDescriptor() throws Exception {
        Path dir = Files.createDirectory(temp.resolve("fc03-replaced"));
        restore(dir, safe());
        var admitted = observe(dir);
        var jdkAdmitted = projection(dir);
        assertThat(decide(dir, admitted)).isEmpty();

        // Replacement at the same path (performed here by the directory's trusted owner; an untrusted principal would need
        // replacement authority that the chain rule refuses).
        Files.move(dir, temp.resolve("fc03-replaced.admitted-original"));
        Files.createDirectory(dir);
        restore(dir, withConditional());
        var replacement = observe(dir);
        assertThat(replacement.identity()).as("a different filesystem object").isNotEqualTo(admitted.identity());
        assertThat(projection(dir)).as("indistinguishable through the JDK projection").isEqualTo(jdkAdmitted);
        assertThat(decide(dir, replacement)).anySatisfy(p -> assertThat(p).containsAnyOf("unparseable DACL", "unsupported entry type"));

        // A replacement carrying the admitted descriptor exactly: still a different object, decided on its own (safe)
        // descriptor; the identity change is what the creation-boundary and double-observation comparisons detect.
        Files.move(dir, temp.resolve("fc03-replaced.second"));
        Files.createDirectory(dir);
        restore(dir, safe());
        var identical = observe(dir);
        assertThat(identical.identity()).isNotEqualTo(admitted.identity()).isNotEqualTo(replacement.identity());
        assertThat(identical.sddl()).isEqualTo(admitted.sddl());
        assertThat(decide(dir, identical)).isEmpty();
    }
}
