package org.genealogyarchive.preservation;

import org.genealogyarchive.data.FileOperationRepository;
import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.OperationLocks;
import org.genealogyarchive.platform.SafeFiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The product's {@link OperationEffects}, as accepted in Phase 2: a worker holds the operation's session advisory lock,
 * which ends with its database session; a receiver holds none and is told from a stopped one by its lease. A failed force or
 * flush is not remembered: whoever works on the operation next establishes it again before relying on it (GAS-P4-043).
 */
public final class AdvisoryEffects implements OperationEffects {

    private static final String LOCK = "file-operation";

    private final OperationLocks locks;
    private final TransactionTemplate tx;
    private final FileOperationRepository operations;

    public AdvisoryEffects(OperationLocks locks, TransactionTemplate tx, FileOperationRepository operations) {
        this.locks = locks;
        this.tx = tx;
        this.operations = operations;
    }

    @Override
    public boolean owned() {
        return false;
    }

    @Override
    public Optional<Work> begin(UUID operationId) {
        return locks.tryLock(LOCK, operationId).map(held -> new AdvisoryWork(operationId, held::close));
    }

    @Override
    public Work beginReceiving(NewOperation operation, String detail) {
        operations.insert(operation, detail);
        return new AdvisoryWork(operation.operationId(), () -> { });
    }

    @Override
    public Work cleanupOf(UUID operationId) {
        return new AdvisoryWork(operationId, () -> { });
    }

    /** The accepted coordination of integrity and recovery: compare-and-set on the content's state, no lock. */
    @Override
    public boolean applyToContent(String what, UUID contentId, Collection<UUID> unfinished, Predicate<Scope> change) {
        return transaction(() -> change.test(new AdvisoryScope()));
    }

    private boolean transaction(BooleanSupplier change) {
        return Boolean.TRUE.equals(tx.execute(status -> {
            boolean changed = change.getAsBoolean();
            if (!changed) {
                status.setRollbackOnly();
            }
            return changed;
        }));
    }

    @Override
    public void requireUnowned(String path) {
        // Every path of the product is unowned.
    }

    private static class AdvisoryScope implements Scope {
        @Override
        public void requireTakingPart(Supplier<? extends Collection<UUID>> others) {
            // The advisory lock covers one operation only, as accepted.
        }

        @Override
        public void protection(SafeFiles.IoAction<?> action) throws IOException {
            action.run();
        }
    }

    private final class AdvisoryWork extends AdvisoryScope implements Work {
        private final UUID operationId;
        private final Runnable end;

        private AdvisoryWork(UUID operationId, Runnable end) {
            this.operationId = operationId;
            this.end = end;
        }

        @Override
        public UUID operationId() {
            return operationId;
        }

        @Override
        public boolean apply(String what, BooleanSupplier change) {
            return transaction(change);
        }

        @Override
        public boolean applyWith(String what, Collection<UUID> others, BooleanSupplier change) {
            return transaction(change);
        }

        @Override
        public <T> T storage(Path subject, SafeFiles.IoAction<T> action) throws IOException {
            return action.run();
        }

        @Override
        public void force(Path file, FileChannel channel) throws IOException {
            channel.force(true);
        }

        @Override
        public void flushNames(Path directory) throws IOException {
            SafeFiles.flushDirectory(directory);
        }

        @Override
        public void settleContent(Path file) throws IOException {
            SafeFiles.forceExisting(file);
        }

        @Override
        public void unrecorded(Path subject) {
            // Seen by the next attempt, which leaves the object alone and blocks.
        }

        @Override
        public void close() {
            end.run();
        }
    }
}
