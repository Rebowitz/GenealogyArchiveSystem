package org.genealogyarchive.data.ownership;

import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.data.ownership.CommitFaults.Fault;
import org.genealogyarchive.data.ownership.EffectTransactions.EffectOutcomeUnknownException;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.sql.Connection;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GAS-P4-045 (D4-46 Assignment 101): after a failure the operation is given up only if it is established that nothing is open: the server
 * says itself what became of a transaction, or the host refused and everything is as it was. In every other case ownership stays.
 */
class EstablishedOutcomeIT extends IsolatedPreservationHarness {

    @Override
    IsolatedPreservation assemble(DataSource on, PreservationFixture of, EffectLifecycle with) {
        admitted = AdmittedEffects.establishingOutcomes(with, on, Duration.ofSeconds(3));
        effects = new OwnedOperationEffects(admitted, with, owner(), on);
        return over(on, of, effects);
    }

    private UUID received() {
        return receive(b("a letter")).operationId();
    }

    private void finishes(UUID id) throws IOException {
        assertThat(token(id)).as("given up").isNull();
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op(id).stagingCleaned()).isTrue();
        assertThat(token(id)).isNull();
        assertThat(originals()).hasSize(1);
        assertThat(count("archival_file")).isEqualTo(1);
    }

    private void staysOwned(UUID id, OperationState state) {
        UUID token = token(id);
        assertThat(token).as("ownership stays").isNotNull();
        assertThat(process(id)).as("nobody else goes on").isFalse();
        isolated.recovery().runOnce();
        FileOperation op = op(id);
        assertThat(op.state()).isEqualTo(state);
        assertThat(token(id)).isEqualTo(token);
    }

    @Test
    void p045_theServerSaysThatItCommitted() throws IOException {
        UUID id = received();
        fx.faults.arm(Point.AFTER_VERIFY_BEFORE_COMMIT, operation -> loseNextCommitReply(true));
        assertThat(process(id)).as("the work goes on by itself").isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(token(id)).isNull();
        assertThat(count("archival_file")).isEqualTo(1);
        assertThat(originals()).hasSize(1);
    }

    @Test
    void p045_theServerSaysThatItDidNotCommit() throws IOException {
        UUID id = received();
        fx.faults.arm(Point.AFTER_VERIFY_BEFORE_COMMIT, operation -> loseNextCommitReply(false));
        assertThatThrownBy(() -> process(id)).isNotInstanceOf(EffectOutcomeUnknownException.class)
                .isInstanceOf(EffectTransactions.NotCommittedException.class);
        assertThat(op(id).state()).isEqualTo(OperationState.PROMOTED);
        assertThat(count("archival_file")).isZero();
        finishes(id);
    }

    /** The transaction may still commit, or nobody can be asked. Then nothing is decided, even where it did commit. */
    @ParameterizedTest
    @ValueSource(strings = {"the session remains", "the server is unreachable"})
    void p045_whatTheServerDoesNotDecideStaysUnknown(String why) throws Exception {
        UUID id = received();
        boolean remains = why.equals("the session remains");
        AtomicReference<Thread> next = new AtomicReference<>();
        AtomicReference<CommitFaults> faults = new AtomicReference<>();
        faults.set(new CommitFaults(ds, c -> {
            if (!next.compareAndSet(Thread.currentThread(), null)) {
                return Fault.NONE;
            }
            faults.get().unreachable = !remains;
            return remains ? Fault.REQUEST_LOST_SESSION_REMAINS : Fault.ACKNOWLEDGMENT_LOST;
        }));
        IsolatedPreservation cut = assemble(faults.get(), fx, lifecycle);
        fx.faults.arm(Point.AFTER_VERIFY_BEFORE_COMMIT, operation -> next.set(Thread.currentThread()));
        try {
            assertThatThrownBy(() -> cut.processor().process(id, () -> { })).isInstanceOf(EffectOutcomeUnknownException.class);
        } finally {
            for (Connection c : faults.get().remaining) {
                c.rollback();
                c.close();
            }
        }
        isolated = assemble(ds, fx, lifecycle);
        staysOwned(id, remains ? OperationState.PROMOTED : OperationState.COMMITTED);
    }

    private void atTheTarget(UUID id, StorageFault fault) {
        AtomicBoolean once = new AtomicBoolean();
        effects.beforeStorage = (operation, subject) -> {
            if (operation.equals(id) && subject.equals(target(id)) && once.compareAndSet(false, true)) {
                fault.happen();
            }
        };
    }

    private interface StorageFault {
        void happen() throws IOException;
    }

    @Test
    void p045_aRefusalThatChangedNothingIsRetried() throws IOException {
        UUID id = received();
        atTheTarget(id, () -> {
            throw new AccessDeniedException(target(id).toString());
        });
        assertThatThrownBy(() -> process(id)).isInstanceOf(RuntimeException.class);
        assertThat(target(id)).doesNotExist();
        finishes(id);
    }

    /** An error is no answer, and an answer is not enough if something is there that was not there before. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void p045_anyOtherStorageFailureKeepsOwnership(boolean refusedButChanged) throws IOException {
        UUID id = received();
        atTheTarget(id, () -> {
            if (refusedButChanged) {
                Files.writeString(target(id), "part");
                throw new AccessDeniedException(target(id).toString());
            }
            throw new IOException("synthetic: device error");
        });
        assertThatThrownBy(() -> process(id)).isInstanceOf(RuntimeException.class);
        staysOwned(id, OperationState.PROMOTING);
    }

    /** Contract s.5.5 C-1: a flush that failed is missing for good, also if the host gave a clear answer. */
    @Test
    void p045_aFailedForceKeepsOwnershipWhateverTheReason() {
        UUID id = received();
        AtomicBoolean once = new AtomicBoolean();
        effects.beforeDurability = (operation, path) -> {
            if (path.equals(target(id)) && once.compareAndSet(false, true)) {
                throw new AccessDeniedException(path.toString());
            }
        };
        assertThatThrownBy(() -> process(id)).isInstanceOf(RuntimeException.class);
        assertThat(once).isTrue();
        staysOwned(id, OperationState.PROMOTING);
    }
}
