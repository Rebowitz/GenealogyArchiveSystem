package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquisition;
import org.genealogyarchive.data.ownership.EffectOwnership.AcquisitionUndecided;
import org.genealogyarchive.data.ownership.EffectOwnership.Refusal;
import org.genealogyarchive.data.ownership.EffectOwnership.Refused;
import org.genealogyarchive.data.ownership.EffectOwnership.Released;
import org.genealogyarchive.data.ownership.EffectTransactions.LockedOperations;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.OperationEffects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Test-only (D4-51, Gate C increment C9): {@link OperationEffects} over the accepted {@link AdmittedEffects}. It is a test
 * source because the product may not depend on effect ownership ({@code ArchitectureTest}). There is no fallback: without
 * admission, the control schema or a free token, nothing starts.
 */
final class OwnedOperationEffects implements OperationEffects {

    /** Runs before each change of the filesystem; it may throw instead of letting the change happen. */
    @FunctionalInterface
    interface BeforeStorage {
        void at(UUID operationId, Path subject) throws IOException;
    }

    /** Runs before each required force ({@code path} is the file) or flush (the directory); it may throw instead. */
    @FunctionalInterface
    interface BeforeDurability {
        void at(UUID operationId, Path path) throws IOException;
    }

    static final class EffectRefusedException extends IllegalStateException {
        private EffectRefusedException(String message) {
            super(message);
        }
    }

    private static final class NotApplied extends RuntimeException {
        private NotApplied() {
            super(null, null, false, false);
        }
    }

    private static final Logger LOG = LoggerFactory.getLogger(OwnedOperationEffects.class);

    private final AdmittedEffects effects;
    private final EffectLifecycle lifecycle;
    private final EffectOwner owner;
    volatile BeforeStorage beforeStorage = (operation, subject) -> { };
    volatile BeforeDurability beforeDurability = (operation, path) -> { };
    /**
     * Negative control: forgets failed durability as the code reviewed by Assignment 80 did (80-01: a later success at the same
     * path was enough; 80-02: the creation of directories was not tracked).
     */
    volatile boolean forgetsFailedDurability;

    OwnedOperationEffects(AdmittedEffects effects, EffectLifecycle lifecycle, EffectOwner owner) {
        this.effects = effects;
        this.lifecycle = lifecycle;
        this.owner = owner;
    }

    @Override
    public boolean owned() {
        return true;
    }

    /** A recorded token is refused whatever its age: there is no reclaim. */
    @Override
    public Optional<Work> begin(UUID operationId) {
        Acquisition a = effects.acquire(operationId, owner);
        if (a instanceof Refused r && r.reason() != Refusal.INSTALLATION_NOT_READY && r.reason() != Refusal.NO_SUCH_OPERATION) {
            LOG.info("Operation {} is not worked on: {}", operationId, r.reason());
            return Optional.empty();
        }
        return Optional.of(new OwnedWork(acquired(operationId, a)));
    }

    @Override
    public Work beginReceiving(NewOperation operation, String detail) {
        return new OwnedWork(acquired(operation.operationId(), effects.acquireInserting(operation, detail, owner)));
    }

    private static EffectInterval acquired(UUID operationId, Acquisition a) {
        return switch (a) {
            case Acquired x -> x.interval();
            case Refused r -> throw new EffectRefusedException("Operation " + operationId + " cannot be worked on: " + r.reason());
            case AcquisitionUndecided u -> throw new EffectRefusedException("Whether operation " + operationId
                    + " is owned is unknown (" + u.backend() + ")");
        };
    }

    @Override
    public Work cleanupOf(UUID operationId) {
        throw new UnconvertedPathException("the cleanup after an administrative end");
    }

    @Override
    public void requireUnowned(String path) {
        throw new UnconvertedPathException(path);
    }

    private final class OwnedWork implements Work {
        private final EffectInterval interval;
        /** Physical effects that did not return; a later one at the same path settles them. */
        private final Set<Path> unsettled = new HashSet<>();
        /** Failed durability and unrecorded effects; nothing settles them within this interval. */
        private final List<String> kept = new ArrayList<>();
        private LockedOperations locked;

        private OwnedWork(EffectInterval interval) {
            this.interval = interval;
        }

        @Override
        public boolean apply(String what, BooleanSupplier change) {
            try {
                return effects.<Boolean>run(what, List.of(interval), operations -> {
                    locked = operations;
                    if (!change.getAsBoolean()) {
                        throw new NotApplied();
                    }
                    return true;
                });
            } catch (NotApplied e) {
                return false;
            } finally {
                locked = null;
            }
        }

        @Override
        public void requireTakingPart(Supplier<? extends Collection<UUID>> operations) {
            locked.require(operations.get());
        }

        @Override
        public <T> T storage(Path subject, SafeFiles.IoAction<T> action) throws IOException {
            requireAuthority();
            boolean before = !unsettled.add(subject);
            try {
                beforeStorage.at(interval.operationId(), subject);
                T result = action.run();
                unsettled.remove(subject);
                return result;
            } catch (FileAlreadyExistsException e) {
                if (!before) {
                    unsettled.remove(subject);
                }
                throw e;
            } finally {
                if (forgetsFailedDurability && Files.isDirectory(subject)) {
                    unsettled.remove(subject);
                }
            }
        }

        private void durable(Path path, SafeFiles.IoAction<?> action) throws IOException {
            boolean established = false;
            try {
                beforeDurability.at(interval.operationId(), path);
                action.run();
                established = true;
            } finally {
                if (!established && !forgetsFailedDurability) {
                    kept.add("not durable: " + path);
                }
            }
        }

        @Override
        public void force(Path file, FileChannel channel) throws IOException {
            durable(file, () -> {
                channel.force(true);
                return null;
            });
        }

        @Override
        public void flushNames(Path directory) throws IOException {
            durable(directory, () -> {
                SafeFiles.flushDirectory(directory);
                return null;
            });
        }

        @Override
        public void settleContent(Path file) throws IOException {
            durable(file, () -> {
                SafeFiles.forceExisting(file);
                return null;
            });
        }

        @Override
        public void protection(SafeFiles.IoAction<?> action) throws IOException {
            requireAuthority();
            action.run();
        }

        private void requireAuthority() {
            interval.requireOpen("a change of the filesystem");
            if (lifecycle.stopped()) {
                throw new EffectRefusedException("Refused: the identity of this process is no longer admitted");
            }
        }

        @Override
        public void unrecorded(Path subject) {
            kept.add("not recorded: " + subject);
        }

        @Override
        public void close() {
            if (unsettled.isEmpty() && kept.isEmpty()) {
                try {
                    if (!(effects.release(interval) instanceof Released)) {
                        LOG.warn("The release of operation {} is not established", interval.operationId());
                    }
                    return;
                } catch (RuntimeException e) {
                    LOG.warn("Operation {} keeps its token for recovery: {}", interval.operationId(), e.getMessage());
                }
            } else {
                LOG.warn("Operation {} keeps its token for recovery; unsettled: {}; {}", interval.operationId(), unsettled, kept);
            }
            effects.withdraw(interval);
        }
    }
}
