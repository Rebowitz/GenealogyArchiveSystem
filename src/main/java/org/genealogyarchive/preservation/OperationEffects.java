package org.genealogyarchive.preservation;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.platform.SafeFiles;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * How the preservation services act on a file operation (Architecture C contract s.5; Gate C increments C9, C11, C12): who may
 * act, in which transactions the results are recorded, and when the work has ended.
 *
 * <p>The product has one implementation, {@link AdvisoryEffects}: the accepted advisory lock and ordinary transactions.
 * The implementation with durable ownership exists only in the test sources (D4-51), so nothing in the product, and no
 * setting, can select it.
 */
public interface OperationEffects {

    /**
     * Whether work rests on durable ownership. The windows that only Architecture C changes (for instance
     * the checks before a repair creates its copy) follow the contract only then; otherwise they are as accepted in Phase 2.
     * The reservation of generations is the same in both (GAS-P4-004).
     */
    boolean owned();

    /** Starts work on an existing operation, or returns nothing if someone else may be working on it. Nothing was done. */
    Optional<Work> begin(UUID operationId);

    /** Records a new operation, with its first event, that the caller goes on to receive. If it throws, there is none. */
    Work beginReceiving(NewOperation operation, String detail);

    /**
     * One transaction that creates an operation and also changes others and what belongs to them: the intent of a destruction
     * (contract s.5.4.2). With durable ownership {@code others} take part, from before the transaction until the end of the
     * returned work, and the new operation is owned from its insertion.
     *
     * @param change records the operation through the {@link Creation}, exactly once; if it throws, nothing was recorded
     * @return work on the new operation, with {@code others} taking part ({@link Work#part})
     * @throws RefusedException if someone else may be working on one of {@code others}; nothing was done
     */
    Work beginCreating(String what, UUID operationId, Collection<UUID> others, Consumer<Creation> change);

    /** The running transaction of {@link #beginCreating}. */
    interface Creation extends Scope {
        void insert(NewOperation operation, String detail);
    }

    /**
     * One transaction about stored content that no operation is the subject of (integrity, recovery; contract s.5.4.2). It
     * commits if {@code change} returns true. With durable ownership every operation of {@code unfinished} takes part, and
     * the transaction is refused while any operation on the content has an open interval; otherwise this is an ordinary
     * transaction, as accepted.
     *
     * @param unfinished the unfinished operations on the content
     * @throws RefusedException if someone may be working on the content; nothing was done
     */
    boolean applyToContent(String what, UUID contentId, Collection<UUID> unfinished, Predicate<Scope> change);

    /** Refused for now because of other work. Nothing was changed; it is safe to try again later. */
    class RefusedException extends IllegalStateException {
        public RefusedException(String message) {
            super(message);
        }
    }

    /**
     * What a transaction relied on had changed, for instance which operations it concerns. It is known to have rolled back
     * completely. {@link BoundedAttempts} may find out again and repeat it.
     */
    final class ChangedException extends RefusedException {
        public ChangedException(String message) {
            super(message);
        }
    }

    /** What a running transaction covers. */
    interface Scope {

        /**
         * Before a change that also touches the rows of other operations (contract s.5.4 T-3): refuses, and so rolls back, if
         * any of them is not taking part.
         */
        void requireTakingPart(Supplier<? extends Collection<UUID>> operations);

        /** Changes the protection of an object. It is examined again before anything relies on it. */
        void protection(SafeFiles.IoAction<?> action) throws IOException;
    }

    /**
     * Work on one operation, by one thread. Every change of the filesystem and every database write that depends on the
     * work goes through this object. {@link #close} never throws, so it hides no failure of the work itself.
     */
    interface Work extends Scope, AutoCloseable {

        /** The operation this is work on. It gives no authority over any other, except one that takes part. */
        UUID operationId();

        /**
         * Lets other operations take part until the end of this work: nobody else works on them meanwhile. With durable
         * ownership every later transaction of this work covers all of them, and if this work cannot be ended properly (see
         * {@link #close}), none of them is given up.
         *
         * @return the first one that someone else may be working on; then none was added
         */
        Optional<UUID> alsoTake(Collection<UUID> others);

        /**
         * This work, acting on an operation that takes part. Its end is the end of this work: closing it does nothing. In the
         * product that nobody else works on the operation is for the caller to see to, as accepted.
         */
        Work part(UUID operationId);

        /**
         * One transaction. It commits if {@code change} returns true, and rolls back if it returns false or throws.
         *
         * @return what {@code change} returned
         */
        boolean apply(String what, BooleanSupplier change);

        /**
         * As {@link #apply}, for a change that also touches the rows of {@code others}. With durable ownership each of them that
         * does not take part already is acquired for this transaction, and given up after it. {@code change} determines the operations again under its locks
         * and passes them to {@link #requireTakingPart}.
         *
         * @throws ChangedException if one was not among {@code others}
         * @throws RefusedException if someone else may be working on one of them; nothing was done
         */
        boolean applyWith(String what, Collection<UUID> others, BooleanSupplier change);

        /**
         * Creates, writes or deletes the object at {@code subject}. Unless the action returns, what it asked for is unsettled
         * (contract s.5.5 C-1), and no later action settles it, at the same path or elsewhere (GAS-P4-045). Only an exclusive
         * create that finds something there ({@link SafeFiles.NothingCreatedException}) is known to have done nothing. An
         * action therefore returns, and does not throw, if something other than storage ends it.
         */
        <T> T storage(Path subject, SafeFiles.IoAction<T> action) throws IOException;

        /** As {@link #storage(Path, SafeFiles.IoAction)}, for a move: it changes what is at both places. */
        <T> T storage(Path from, Path to, SafeFiles.IoAction<T> action) throws IOException;

        /**
         * Forces what was written to {@code file} to storage. If this, {@link #flushNames} or {@link #settleContent} does not
         * return, nothing that relies on the outcome is recorded, and a later attempt establishes it again (GAS-P4-043). With
         * durable ownership the outcome is missing for good (contract s.5.5 C-1): ownership is not given up at the end of the
         * work, whatever succeeds later, at that path or elsewhere.
         */
        void force(Path file, FileChannel channel) throws IOException;

        /** Makes creations and deletions in {@code directory} durable where the host supports it (not on Windows). */
        void flushNames(Path directory) throws IOException;

        /** Forces the bytes of a finished copy that this work may not have written itself ({@link SafeFiles#forceExisting}). */
        void settleContent(Path file) throws IOException;

        /**
         * What was done at {@code subject} could not be recorded, or what an earlier request did there is not known although a
         * repetition returned: ownership is not given up at the end of the work.
         */
        void unrecorded(Path subject);

        /**
         * Ends the work. Ownership is given up only if nothing is unsettled or unrecorded, every required force and flush
         * returned, and every transaction's outcome is known.
         */
        @Override
        void close();
    }
}
