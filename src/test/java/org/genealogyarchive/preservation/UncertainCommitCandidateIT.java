package org.genealogyarchive.preservation;

import org.genealogyarchive.candidate.CandidateServices;
import org.genealogyarchive.data.ownership.EffectTransactions;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C14: the server really ends the session within a COMMIT of the worker's ordinary ingest, over the services of the integrated
 * candidate. The runtime may neither archive twice, nor go on by assumption, nor use the connection again.
 */
@ExtendWith(CandidateServices.class)
class UncertainCommitCandidateIT {

    @TempDir
    Path temp;

    @ParameterizedTest
    @CsvSource({
            "taken, OLD.effect_interval_id IS NULL AND NEW.effect_interval_id IS NOT NULL",
            "archived, OLD.state <> 'COMMITTED' AND NEW.state = 'COMMITTED'",
            "released, OLD.effect_interval_id IS NOT NULL AND NEW.effect_interval_id IS NULL"})
    void theSessionEndsWithinTheCommit(String commit, String when) throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp)) {
            JdbcClient dba = JdbcClient.create(fx.ds);
            byte[] bytes = "a letter".getBytes(StandardCharsets.UTF_8);
            UUID operation = fx.receive(fx.editor, "letter.txt", bytes).operationId();
            // Deferred to the COMMIT, once: a sequence is not rolled back.
            dba.sql("""
                    CREATE SEQUENCE gas.test_commits;
                    CREATE FUNCTION gas.test_end_session() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path = pg_catalog AS $$
                    BEGIN
                        IF nextval('gas.test_commits') = 1 THEN
                            PERFORM pg_terminate_backend(pg_backend_pid());
                        END IF;
                        RETURN NULL;
                    END $$;
                    CREATE CONSTRAINT TRIGGER test_commit AFTER UPDATE ON gas.file_operation DEFERRABLE INITIALLY DEFERRED
                        FOR EACH ROW WHEN (%s) EXECUTE FUNCTION gas.test_end_session();
                    """.formatted(when)).update();
            boolean undecided = commit.equals("archived");
            if (undecided) {
                // The accepted rule (contract s.5.1 (c)): an effect whose COMMIT is unconfirmed is not decided by the runtime. It stops there.
                assertThatThrownBy(() -> fx.process(operation)).isInstanceOf(EffectTransactions.EffectOutcomeUnknownException.class);
            } else {
                fx.process(operation);
            }
            assertThat(dba.sql("SELECT is_called FROM gas.test_commits").query(Boolean.class).single()).as("the session was ended").isTrue();
            fx.process(operation);
            // Undecided, it stays owned and nobody goes on with it (GAS-P4-045, open); otherwise the next attempt finishes it.
            assertThat(fx.operation(operation).state()).isEqualTo(undecided ? OperationState.PROMOTED : OperationState.COMPLETED);
            assertThat(tokens(dba)).isEqualTo(undecided ? 1 : 0);
            assertThat(dba.sql("SELECT count(*) FROM gas.archival_file").query(Long.class).single()).isEqualTo(undecided ? 0 : 1);
            // The runtime itself goes on, with sound connections.
            fx.ingest(fx.editor, "next.txt", "the next one".getBytes(StandardCharsets.UTF_8));
            assertThat(tokens(dba)).isEqualTo(undecided ? 1 : 0);
        }
    }

    private static long tokens(JdbcClient dba) {
        return dba.sql("SELECT count(*) FROM gas.file_operation WHERE effect_interval_id IS NOT NULL").query(Long.class).single();
    }
}
