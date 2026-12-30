package org.genealogyarchive.candidate;

import org.genealogyarchive.candidate.CandidateFixture.Proc;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.testsupport.ArchiveFixtures;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;
import org.genealogyarchive.testsupport.TestDatabase;
import org.genealogyarchive.testsupport.WebSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C14: an archive that the ordinary product made, filled and left with unfinished work under one database role is taken over
 * by the candidate's real commands and used by its real services. Everything is disposable.
 */
class C14ExistingArchiveIT {

    @TempDir
    Path temp;

    @Test
    void c14_up_anInheritedArchiveIsRefusedWhileItsHistoryIsUnsafeAndThenTakenOver() throws Exception {
        TestDatabase db = TestDatabase.createOwnedByOneRole();
        byte[] large = new byte[3_000_000];
        new java.util.Random(9).nextBytes(large);
        PreservationFixture fx;
        try {
            fx = PreservationFixture.in(db, Files.createDirectory(temp.resolve("archive")));
        } catch (Exception e) {
            db.close();
            throw e;
        }
        ArchivalFile kept = fx.ingest(fx.editor, "kept.tif", large);
        UUID partial = fx.receive(fx.editor, "unfinished.tif", new byte[3_000_001]).operationId();
        fx.faults.crashAt(Point.DURING_COPY);
        assertThatThrownBy(() -> fx.process(partial)).isInstanceOf(SimulatedCrash.class);
        UUID staged = fx.receive(fx.editor, "waiting.tif", new byte[] {1, 2, 3}).operationId();
        fx.ds.close(); // the former role has no session left; the database goes on

        TestDatabase.Roles roles = db.provisionExisting();
        try (CandidateFixture c = new CandidateFixture(Files.createDirectory(temp.resolve("installation")), db, roles)) {
            c.staging = fx.staging;
            c.configure(fx.volumeId, fx.volumeRoot);
            UUID archive = c.sql.sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single();

            // GAS-P4-004 as an older build may have left it: a second unfinished operation that plans the same location.
            UUID overlap = UUID.randomUUID();
            c.sql.sql("""
                    INSERT INTO gas.file_operation SELECT (jsonb_populate_record(NULL::gas.file_operation, to_jsonb(o)
                        || '{"operation_id": "%s", "batch_id": null, "item_key": null, "staging_name": null, "target_created": false}')).*
                      FROM gas.file_operation o WHERE o.operation_id = '%s'""".formatted(overlap, partial)).update();
            String[] transition = c.maintain("--request=transition", "--archive=" + archive);
            Proc refused = c.run(transition);
            assertThat(refused.process.exitValue()).as(refused.said()).isEqualTo(Candidate.EXIT_REFUSED);
            assertThat(refused.said()).contains("REFUSED", "UNSAFE_ACTIVE");
            // Nothing opened again: no role, no application, no way for a service.
            assertThat(c.runtimeOpen()).isFalse();
            assertThat(c.application).doesNotExist();
            assertThat(c.run("worker").process.exitValue()).isNotZero();
            assertThat(c.run(c.maintain("--request=reopen")).said()).contains("REFUSED");
            assertThat(c.sql.sql("SELECT count(*) FROM gas.file_operation WHERE operation_id = :id AND state = 'PROMOTING'").param("id", overlap)
                    .query(Long.class).single()).as("reported, and left as it is").isEqualTo(1);
            // The candidate resolves no history. Only the test may take back what it put there.
            try (var dba = db.connectAsDba(); var st = dba.createStatement()) {
                st.execute("SET search_path = gas; SET session_replication_role = 'replica'"); // not even the test may delete history otherwise
                st.execute("DELETE FROM gas.file_operation WHERE operation_id = '" + overlap + "'");
            }

            boolean migrated = c.sql.sql("SELECT to_regclass('gas.installation_state') IS NOT NULL").query(Boolean.class).single();
            c.done(migrated ? c.maintain("--request=maintain") : transition);
            assertThat(c.mode()).isEqualTo("READY");
            assertThat(c.sql.sql("SELECT rolcanlogin FROM pg_roles WHERE rolname = :r").param("r", c.db.name() + "_former").query(Boolean.class)
                    .single()).as("the former role stays retired").isFalse();
            assertThat(c.run(transition).said()).as("only once").contains("REFUSED");

            c.observe();
            Proc web = c.start("serve");
            Proc worker = c.start("worker");
            WebSession s = new WebSession(Integer.parseInt(web.await("SERVING")));
            assertThat(WebSession.location(s.signIn("editor1", ArchiveFixtures.PASSWORD))).doesNotContain("error");
            worker.await("WORKING");
            for (UUID operation : List.of(partial, staged)) {
                C14CandidateIT.archived(s, operation);
            }
            assertThat(s.getBytes("/files/" + kept.fileId() + "/download").body()).isEqualTo(large);
            C14CandidateIT.archived(s, C14CandidateIT.upload(s, "new.tif", new byte[] {4, 5}));
            assertThat(c.sql.sql("SELECT count(*) FROM gas.quarantine_object WHERE operation_id = :id").param("id", partial).query(Long.class).single())
                    .as("the partial copy of before was kept aside").isEqualTo(1);
            c.stopAll();
            assertThat(c.unowned()).isEmpty();
        }
    }
}
