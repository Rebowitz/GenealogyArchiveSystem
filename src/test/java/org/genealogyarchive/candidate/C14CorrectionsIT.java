package org.genealogyarchive.candidate;

import org.genealogyarchive.candidate.CandidateFixture.Proc;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Findings 100-01 to 100-03 (D4-46 Assignment 101), by the real maintenance command in processes of its own. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class C14CorrectionsIT {

    private CandidateFixture c;

    @BeforeAll
    void bootstrap(@TempDir Path temp) throws Exception {
        c = CandidateFixture.fresh(temp);
        c.done(c.maintain("--request=bootstrap", "--name=Candidate Archive"));
    }

    @AfterEach
    void stop() {
        c.stopAll();
    }

    @AfterAll
    void end() {
        c.close();
    }

    private String refused(String request, String why) throws Exception {
        Proc p = c.run(c.maintain("--request=" + request));
        assertThat(p.process.exitValue()).as(p.said()).isEqualTo(Candidate.EXIT_REFUSED);
        assertThat(p.said()).contains("REFUSED", why);
        return p.said();
    }

    /** Killed at that action of the host. */
    private void interrupted(String action) throws Exception {
        Proc p = c.start(List.of("gas.test.stop-at=" + action), c.maintain("--request=maintain"));
        p.await("STOPPED");
        p.kill();
    }

    /** All that maintenance could change: every file of the fixture, the receipts and the runtime role's login. */
    static Map<String, String> state(CandidateFixture c) throws Exception {
        Map<String, String> state = new TreeMap<>(Map.of("login", "" + c.runtimeOpen()));
        try (var files = Files.walk(c.etc.getParent())) {
            for (Path f : files.toList()) {
                state.put(f.toString(), Files.isRegularFile(f) ? ProtectedFiles.sha256(f) : "");
            }
        }
        return state;
    }

    /**
     * An exit was interrupted, taken up and finished. Then another entry into maintenance has frozen the host and ended there: in the database
     * nothing differs from the finished exit. A record that has lost its end describes that exit as pending. In the last case the runtime role
     * was closed as well.
     */
    @Test
    void c14_09_anExitThatEndedIsNotTakenUpAgainFromALostRecord() throws Exception {
        Path record = c.admin.resolve(AttemptRecord.FILE_NAME);
        interrupted("unfreeze:1");
        byte[] pending = Files.readAllBytes(record);
        assertThat(c.done(c.maintain("--request=reopen"))).as("the genuine interruption is taken up").contains("DONE");
        byte[] closed = Files.readAllBytes(record);
        interrupted("frozen:1");
        List<String> receipts = c.receipts();
        assertThat(c.mode()).isEqualTo("READY");
        assertThat(c.runtimeOpen()).isTrue();

        Map<String, byte[]> lost = new TreeMap<>(Map.of("1 the closing entry is lost", pending,
                "2 the closing entry is torn", Arrays.copyOf(closed, closed.length - 5), "3 the record is gone", new byte[0], "4 the runtime role is closed too", pending));
        for (Map.Entry<String, byte[]> l : lost.entrySet()) {
            boolean closedToo = l.getKey().startsWith("4");
            if (closedToo) {
                interrupted("observe:1");
            }
            Files.delete(record);
            if (l.getValue().length > 0) {
                Files.write(record, l.getValue());
            }
            refused("reopen", "no exit is pending");
            assertThat(c.runtimeOpen()).as(l.getKey()).isEqualTo(!closedToo);
            assertThat(c.application).as(l.getKey()).doesNotExist();
            assertThat(c.receipts()).as(l.getKey()).isEqualTo(receipts);
        }
        // What remains is complete maintenance, and it is possible.
        assertThat(c.done(c.maintain("--request=maintain"))).contains("DONE");
        assertThat(c.receipts()).hasSize(receipts.size() + 2);
        assertThat(c.runtimeOpen()).isTrue();
        assertThat(c.application).exists();
    }

    /** The other half of the evidence is lost: a genuine interruption is not taken up either, and complete maintenance ends it. */
    @Test
    void c14_10_withoutTheWitnessAnInterruptedExitNeedsCompleteMaintenance() throws Exception {
        interrupted("unfreeze:1");
        Files.deleteIfExists(c.etc.resolve("maintenance-exit"));
        refused("reopen", "no exit is pending");
        assertThat(c.application).doesNotExist();
        assertThat(c.done(c.maintain("--request=maintain"))).contains("DONE");
        assertThat(c.application).exists();
    }

    @Test
    void c14_11_aDirectoryOfSomethingElseIsRefusedBeforeAnythingIsChanged() throws Exception {
        for (Path directory : List.of(c.admin, c.staging)) {
            Path witness = DisposableFixture.witness(directory);
            byte[] own = Files.exists(witness) ? Files.readAllBytes(witness) : null;
            Files.writeString(witness, DisposableFixture.TOKEN_PREFIX + UUID.randomUUID());
            Map<String, String> before = state(c);
            refused("maintain", "is not disposable test storage");
            assertThat(state(c)).isEqualTo(before);
            if (own != null) {
                Files.write(witness, own);
            }
        }
    }

    @Test
    void c14_12_onlyThePackageThatRunsIsInstalled() throws Exception {
        byte[] target = Files.readAllBytes(c.target);
        try {
            Files.writeString(c.target, "another application");
            Map<String, String> before = state(c);
            refused("maintain", "maintained only by the package it is maintained to");
            assertThat(state(c)).isEqualTo(before);
            Files.write(c.target, target);
            interrupted("unfreeze:1");
            Path aside = c.application.resolveSibling(c.application.getFileName() + ".frozen");
            for (Path f : List.of(c.target, aside)) {
                Files.writeString(f, "another application");
            }
            refused("reopen", "maintained only by the package it is maintained to");
            assertThat(c.application).doesNotExist();
            Files.write(c.target, target);
            Files.write(aside, target);
            assertThat(c.done(c.maintain("--request=reopen"))).contains("DONE");
            assertThat(c.application).hasSameBinaryContentAs(c.target);
        } finally {
            Files.write(c.target, target);
        }
    }
}
