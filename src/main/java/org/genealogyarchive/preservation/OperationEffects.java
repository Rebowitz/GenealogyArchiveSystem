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
import java.util.function.Supplier;

/**
 * How the ingest and repair services act on a file operation (Architecture C contract s.5; Gate C increment C9): who may
 * act, in which transactions the results are recorded, and when the work has ended.
 *
 * <p>The product has one implementation, {@link AdvisoryEffects}: the accepted advisory lock and ordinary transactions.
 * The implementation with durable ownership exists only in the test sources (D4-51), so nothing in the product, and no
 * setting, can select it.
 */
public interface OperationEffects {

    /**
     * Whether work rests on durable ownership. The windows that Architecture C changes (generation reservation, the checks
     * before a repair creates its copy) follow the contract only then; otherwise they are as accepted in Phase 2.
     */
    boolean owned();

    /** Starts work on an existing operation, or returns nothing if someone else may be working on it. Nothing was done. */
    Optional<Work> begin(UUID operationId);

    /** Records a new operation, with its first event, that the caller goes on to receive. If it throws, there is none. */
    Work beginReceiving(NewOperation operation, String detail);

    /**
     * The removal of the staged upload of an operation that administration or destruction has just ended. The caller sees to
     * it that nobody else works on the operation, as accepted; nothing is acquired here.
     *
     * @throws UnconvertedPathException if work rests on durable ownership; nothing was done
     */
    Work cleanupOf(UUID operationId);

    /**
     * Called before the first effect of a path that has not been converted to durable ownership.
     *
     * @throws UnconvertedPathException if work rests on durable ownership; nothing was done
     */
    void requireUnowned(String path);

    /** The path would act without the ownership its effects need. */
    final class UnconvertedPathException extends IllegalStateException {
        public UnconvertedPathException(String path) {
            super("Refused: " + path + " is not converted to durable ownership; nothing was done");
        }
    }

    /**
     * Work on one operation, by one thread. Every change of the filesystem and every database write that depends on the
     * work goes through this object. {@link #close} never throws, so it hides no failure of the work itself.
     */
    interface Work extends AutoCloseable {

        /**
         * One transaction. It commits if {@code change} returns true, and rolls back if it returns false or throws.
         *
         * @return what {@code change} returned
         */
        boolean apply(String what, BooleanSupplier change);

        /**
         * Within {@link #apply}, before a change that also touches the rows of other operations (contract s.5.4 T-3):
         * refuses, and so rolls back, if any of them is not taking part.
         */
        void requireTakingPart(Supplier<? extends Collection<UUID>> operations);

        /**
         * Creates, writes or deletes the object at {@code subject}. Unless the action returns, what is there is unsettled
         * (contract s.5.5 C-1) until a later action on the same path returns. Only an exclusive create that finds something
         * there is known to have done nothing.
         *
         * <p>That a later action can settle the path does not excuse a failed force or flush: see {@link #force}.
         */
        <T> T storage(Path subject, SafeFiles.IoAction<T> action) throws IOException;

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

        /** Changes the protection of an object. It is examined again before anything relies on it. */
        void protection(SafeFiles.IoAction<?> action) throws IOException;

        /** What was done at {@code subject} could not be recorded: ownership is not given up at the end of the work. */
        void unrecorded(Path subject);

        /**
         * Ends the work. Ownership is given up only if nothing is unsettled or unrecorded, every required force and flush
         * returned, and every transaction's outcome is known.
         */
        @Override
        void close();
    }
}
