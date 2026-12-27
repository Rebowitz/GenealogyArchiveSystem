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
        return locks.tryLock(LOCK, operationId).map(held -> new AdvisoryWork(held::close));
    }

    @Override
    public Work beginReceiving(NewOperation operation, String detail) {
        operations.insert(operation, detail);
        return new AdvisoryWork(() -> { });
    }

    @Override
    public Work cleanupOf(UUID operationId) {
        return new AdvisoryWork(() -> { });
    }

    @Override
    public void requireUnowned(String path) {
        // Every path of the product is unowned.
    }

    private final class AdvisoryWork implements Work {
        private final Runnable end;

        private AdvisoryWork(Runnable end) {
            this.end = end;
        }

        @Override
        public boolean apply(String what, BooleanSupplier change) {
            return Boolean.TRUE.equals(tx.execute(status -> {
                boolean changed = change.getAsBoolean();
                if (!changed) {
                    status.setRollbackOnly();
                }
                return changed;
            }));
        }

        @Override
        public void requireTakingPart(Supplier<? extends Collection<UUID>> others) {
            // The advisory lock covers this operation only, as accepted.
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
        public void protection(SafeFiles.IoAction<?> action) throws IOException {
            action.run();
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
