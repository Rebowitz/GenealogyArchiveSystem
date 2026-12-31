package org.genealogyarchive.data.ownership;

import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.data.ownership.CommitFaults.Fault;
import org.genealogyarchive.data.ownership.EffectTransactions.EffectOutcomeUnknownException;
import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.OperationEffects;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GAS-P4-045 (D4-46 Assignments 101 and 103): after a failure the operation is given up only if it is established that nothing is open: the
 * server says itself what became of a transaction, or an exclusive creation found something there. An error from storage is never
 * enough, whatever its kind, whatever is seen afterwards, and whatever succeeds later. In all these cases ownership stays.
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

    /** The host said no, and nothing is there. That was enough for Assignment 101; it does not show that every request is settled. */
    @Test
    void p045_aRefusalAfterWhichNothingIsSeenKeepsOwnership() {
        UUID id = received();
        atTheTarget(id, () -> {
            throw new AccessDeniedException(target(id).toString());
        });
        assertThatThrownBy(() -> process(id)).isInstanceOf(RuntimeException.class);
        assertThat(target(id)).doesNotExist();
        staysOwned(id, OperationState.PROMOTING);
    }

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

    // ---- a later success (D4-46 Assignment 103) -----------------------------------------------------------------------------------

    /** The schedule of Assignment 102: writing the staged file fails, and its removal, or finding it gone, and the flush succeed. */
    @ParameterizedTest
    @CsvSource({"false,false", "false,true", "true,false", "true,true"})
    void p045_aFailedStagingWriteOutlastsItsCleanup(boolean refused, boolean written) {
        AtomicReference<UUID> id = new AtomicReference<>();
        effects.beforeStorage = (operation, subject) -> {
            if (id.compareAndSet(null, operation)) {
                if (written) {
                    Files.writeString(subject, "part");
                }
                throw refused ? new AccessDeniedException(subject.toString()) : new IOException("synthetic: device error");
            }
        };
        FileOperation op = receive(b("a letter"));
        assertThat(op.operationId()).isEqualTo(id.get());
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        assertThat(op.stagingCleaned()).as("the cleanup itself succeeded").isTrue();
        assertThat(staged(id.get())).doesNotExist();
        assertKept(id.get(), token(id.get()));
    }

    /** What ends the upload is not storage: every request had returned, and the removal is the last of them. */
    @Test
    void p045_anUploadThatItsSenderBreaksOffLeavesNothingOpen() {
        FileOperation op = receive(100, new java.io.InputStream() {
            private boolean sent;

            @Override
            public int read() throws IOException {
                throw new AccessDeniedException("synthetic: the connection, not storage");
            }

            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException {
                if (sent) {
                    return read();
                }
                sent = true;
                buffer[offset] = 'x';
                return 1;
            }
        });
        assertThat(op.state()).isEqualTo(OperationState.ABANDONED);
        assertThat(op.stagingCleaned()).isTrue();
        assertThat(token(op.operationId())).isNull();
    }

    private interface Steps {
        void run(OperationEffects.Work work, Path place) throws IOException;
    }

    /** Does this as work on a received operation, in a directory of its own. @return whether the ownership was given up at the end */
    private boolean givenUp(Steps steps) throws IOException {
        UUID id = received();
        Path directory = Files.createDirectory(temp.resolve("work-" + id));
        try (OperationEffects.Work work = effects.begin(id).orElseThrow()) {
            steps.run(work, directory.resolve("object"));
            // Whatever happened before, all this succeeds, at the same path.
            for (int i = 0; i < 2; i++) {
                work.storage(directory.resolve("object"), () -> {
                    Files.deleteIfExists(directory.resolve("object"));
                    work.flushNames(directory);
                    return null;
                });
            }
        }
        if (token(id) == null) {
            return true;
        }
        assertKept(id, token(id));
        return false;
    }

    private static void fails(OperationEffects.Work work, Path place, SafeFiles.IoAction<?> action) {
        assertThatThrownBy(() -> work.storage(place, action)).isInstanceOf(Exception.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"device", "denied", "not found", "exists", "not empty", "in use", "unchecked"})
    void p045_noLaterSuccessSettlesAnEarlierRequest(String kind) throws IOException {
        assertThat(givenUp((work, place) -> fails(work, place, () -> {
            Exception failure = switch (kind) {
                case "denied" -> new AccessDeniedException(place.toString());
                case "not found" -> new NoSuchFileException(place.toString());
                case "exists" -> new FileAlreadyExistsException(place.toString());
                case "not empty" -> new DirectoryNotEmptyException(place.toString());
                case "in use" -> new FileSystemException(place.toString(), null, "it is being used by another process");
                case "unchecked" -> new IllegalStateException("synthetic");
                default -> new IOException("synthetic: device error");
            };
            if (failure instanceof IOException e) {
                throw e;
            }
            throw (RuntimeException) failure;
        }))).isFalse();
    }

    @Test
    void p045_anExclusiveCreationThatFoundSomethingDidNothing() throws IOException {
        Steps refused = (work, place) -> {
            Files.writeString(place, "somebody else's");
            fails(work, place, () -> SafeFiles.createExclusive(place));
            assertThat(place).hasContent("somebody else's");
        };
        assertThat(givenUp((work, place) -> { })).as("nothing failed").isTrue();
        assertThat(givenUp(refused)).isTrue();
        assertThat(givenUp((work, place) -> {
            fails(work, place, () -> {
                throw new IOException("synthetic: device error");
            });
            refused.run(work, place);
        })).as("it settles nothing but itself").isFalse();
        assertThat(givenUp((work, place) -> {
            Path other = Files.writeString(place.resolveSibling("other"), "x");
            fails(work, place, () -> SafeFiles.createExclusive(other));
        })).as("an answer about another object").isFalse();
    }

    /** A real move that the host refuses, and one that fails after something happened at only one of the two places. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void p045_aFailedMoveConcernsBothPlaces(boolean half) throws IOException {
        assertThat(givenUp((work, place) -> {
            Path to = place.resolveSibling("quarantined");
            Files.writeString(place, "the object");
            if (!half) {
                Files.writeString(to, "in the way");
            }
            assertThatThrownBy(() -> work.storage(place, to, () -> {
                if (half) {
                    Files.copy(place, to);
                    throw new NoSuchFileException(to.toString());
                }
                return Files.move(place, to);
            })).isInstanceOf(FileSystemException.class);
            for (Path p : List.of(place, to)) {
                work.storage(p, () -> Files.deleteIfExists(p));
            }
        })).isFalse();
        assertThat(givenUp((work, place) -> {
            Files.writeString(place, "the object");
            work.storage(place, place.resolveSibling("quarantined"), () -> Files.move(place, place.resolveSibling("quarantined")));
        })).as("a move that returned").isTrue();
    }

    @Test
    void p045_aFailedForceFlushOrProtectionOutlastsLaterSuccess() throws IOException {
        for (String what : List.of("force", "flush", "settle", "protection")) {
            AtomicBoolean once = new AtomicBoolean();
            assertThat(givenUp((work, place) -> {
                effects.beforeDurability = (operation, path) -> {
                    if (once.compareAndSet(false, true)) {
                        throw new IOException("synthetic: not durable");
                    }
                };
                Files.writeString(place, "x");
                for (int i = 0; i < 2; i++) {
                    boolean first = i == 0;
                    ThrowingCallable step = () -> {
                        switch (what) {
                            case "force" -> {
                                try (FileChannel c = FileChannel.open(place, StandardOpenOption.WRITE)) {
                                    work.force(place, c);
                                }
                            }
                            case "flush" -> work.flushNames(place.getParent());
                            case "settle" -> work.settleContent(place);
                            default -> {
                                once.set(true);
                                work.protection(() -> {
                                    if (first) {
                                        throw new AccessDeniedException(place.toString());
                                    }
                                    return null;
                                });
                            }
                        }
                    };
                    if (first) {
                        assertThatThrownBy(step).isInstanceOf(IOException.class);
                    } else {
                        assertThatCode(step).doesNotThrowAnyException();
                    }
                }
            })).as(what).isFalse();
        }
    }

    /** Windows only repeats such calls. An error there that is not "in use" stays open although the repetition returns. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void p045_aRepetitionDoesNotHideAnEarlierRequest(boolean inUse) throws IOException {
        boolean windows = SafeFiles.host() == HostPlatform.WINDOWS;
        AtomicInteger calls = new AtomicInteger();
        assertThat(givenUp((work, place) -> {
            try {
                work.storage(place, () -> SafeFiles.withSharingRetry(() -> {
                    if (calls.incrementAndGet() == 1) {
                        throw new FileSystemException(place.toString(), null, inUse
                                ? "The process cannot access the file because it is being used by another process" : "I/O device error");
                    }
                    return null;
                }, e -> work.unrecorded(place)));
                assertThat(windows).isTrue();
            } catch (FileSystemException e) {
                assertThat(windows).isFalse();
            }
        })).isEqualTo(windows && inUse);
        assertThat(calls).hasValue(windows ? 2 : 1);
    }

    /** What the database established says nothing about storage. */
    @ParameterizedTest
    @CsvSource({"true,false", "false,false", "true,true", "false,true"})
    void p045_aDecidedTransactionDoesNotSettleStorage(boolean committed, boolean open) throws IOException {
        assertThat(givenUp((work, place) -> {
            if (open) {
                fails(work, place, () -> {
                    throw new IOException("synthetic: device error");
                });
            }
            loseNextCommitReply(committed);
            ThrowingCallable change = () -> work.apply("a note", () -> {
                isolated.context().operations().note(work.operationId(), "decided");
                return true;
            });
            if (committed) {
                assertThatCode(change).doesNotThrowAnyException();
            } else {
                assertThatThrownBy(change).isInstanceOf(EffectTransactions.NotCommittedException.class);
            }
        })).isEqualTo(!open);
    }

    /** Work that has ended, given up or not, does nothing more. */
    @Test
    void p045_endedWorkHasNoFurtherEffect() throws IOException {
        AtomicReference<OperationEffects.Work> ended = new AtomicReference<>();
        AtomicBoolean ran = new AtomicBoolean();
        for (boolean open : new boolean[] {false, true}) {
            assertThat(givenUp((work, place) -> {
                ended.set(work);
                if (open) {
                    fails(work, place, () -> {
                        throw new IOException("synthetic: device error");
                    });
                }
            })).isEqualTo(!open);
            assertThatThrownBy(() -> ended.get().storage(temp.resolve("late"), () -> {
                ran.set(true);
                return null;
            })).isInstanceOf(RuntimeException.class);
        }
        assertThat(ran).isFalse();
    }
}
