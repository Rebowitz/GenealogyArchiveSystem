package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquisition;
import org.genealogyarchive.data.ownership.EffectOwnership.AcquisitionUndecided;
import org.genealogyarchive.data.ownership.EffectOwnership.Refusal;
import org.genealogyarchive.data.ownership.EffectOwnership.Refused;
import org.genealogyarchive.data.ownership.EffectOwnership.Released;
import org.genealogyarchive.data.ownership.EffectTransactions.EffectOutcomeUnknownException;
import org.genealogyarchive.data.ownership.EffectTransactions.LateOperationException;
import org.genealogyarchive.data.ownership.EffectTransactions.LockedOperations;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.OperationEffects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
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
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Test-only (D4-51, Gate C increments C9, C11, C12): {@link OperationEffects} over the accepted {@link AdmittedEffects}. It is a test
 * source because the product may not depend on effect ownership ({@code ArchitectureTest}). There is no fallback: without
 * admission, the control schema, or a token that is free or can be reclaimed, nothing starts.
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

    /** Runs before each transaction, when it is known which operations are to take part; other sessions may act here. */
    @FunctionalInterface
    interface BeforeTransaction {
        void at(String what);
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
    private final JdbcClient jdbc;
    private final OwnTransactions contentTransactions;
    /** From here on this process ends work as if it had died: its tokens stay, and only its database sessions end. */
    volatile boolean died;
    volatile BeforeTransaction beforeTransaction = what -> { };
    volatile BeforeStorage beforeStorage = (operation, subject) -> { };
    volatile BeforeDurability beforeDurability = (operation, path) -> { };
    /**
     * Negative control: forgets failed durability as the code reviewed by Assignment 80 did (80-01: a later success at the same
     * path was enough; 80-02: the creation of directories was not tracked).
     */
    volatile boolean forgetsFailedDurability;

    OwnedOperationEffects(AdmittedEffects effects, EffectLifecycle lifecycle, EffectOwner owner, DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
        this.contentTransactions = new OwnTransactions(dataSource, lifecycle::requireNotStopped);
        this.effects = effects;
        this.lifecycle = lifecycle;
        this.owner = owner;
    }

    @Override
    public boolean owned() {
        return true;
    }

    /** T-1, or T-6 if someone else's token is recorded. */
    private Acquisition take(UUID operationId) {
        Acquisition a = effects.acquire(operationId, owner);
        return a instanceof Refused r && r.reason() == Refusal.ALREADY_OWNED ? effects.reclaim(operationId, owner) : a;
    }

    @Override
    public Optional<Work> begin(UUID operationId) {
        Acquisition a = take(operationId);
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
        throw new UnconvertedPathException("work or cleanup under the exclusion of a destruction");
    }

    @Override
    public void requireUnowned(String path) {
        throw new UnconvertedPathException(path);
    }

    /**
     * Acquires or reclaims each operation, in UUID order, for one transaction.
     *
     * @throws RefusedException if one of them carries a token or is busy; what was acquired is given up again
     */
    private List<EffectInterval> join(Collection<UUID> operations) {
        List<EffectInterval> joined = new ArrayList<>();
        try {
            for (UUID id : LockSequence.ordered(operations)) {
                Acquisition a = take(id);
                if (a instanceof Refused r && r.reason() != Refusal.INSTALLATION_NOT_READY) {
                    throw new RefusedException("Operation " + id + " may be in progress elsewhere: " + r.reason());
                }
                joined.add(acquired(id, a));
            }
            return joined;
        } catch (RuntimeException e) {
            part(joined);
            throw e;
        }
    }

    /** Nothing but the transaction was done under these intervals, so they end with it, unless its outcome is unknown. */
    private void part(List<EffectInterval> joined) {
        for (EffectInterval interval : joined) {
            try {
                effects.release(interval);
            } catch (RuntimeException e) {
                LOG.warn("Operation {} keeps its token for recovery: {}", interval.operationId(), e.getMessage());
                effects.withdraw(interval);
            }
        }
    }

    /** Commits if {@code change} returns true. */
    private boolean transaction(String what, List<EffectInterval> intervals, Predicate<LockedOperations> change) {
        try {
            return effects.<Boolean>run(what, intervals, operations -> {
                if (!change.test(operations)) {
                    throw new NotApplied();
                }
                return true;
            });
        } catch (NotApplied e) {
            return false;
        }
    }

    /**
     * Contract s.5.4.2, s.5.8: there is no fictitious operation row. The unfinished operations on the content are acquired, so
     * none of them has or gets an open interval meanwhile. Any other recorded token on an operation of the content refuses,
     * unless it can be reclaimed.
     */
    @Override
    public boolean applyToContent(String what, UUID contentId, Collection<UUID> concerned, Predicate<Scope> change) {
        beforeTransaction.at(what);
        Set<UUID> unfinished = new HashSet<>(concerned);
        unfinished.addAll(openOn(contentId));
        List<EffectInterval> joined = join(unfinished);
        try {
            if (!joined.isEmpty()) {
                return transaction(what, joined, operations -> {
                    requireNoOtherInterval(contentId, unfinished);
                    return change.test(new ContentScope(operations));
                });
            }
            try (EffectLifecycle.Registration registration = lifecycle.start(what)) {
                return contentTransactions.<Boolean>execute(what, status -> {
                    requireReady();
                    requireNoOtherInterval(contentId, unfinished);
                    if (!change.test(new ContentScope(null))) {
                        throw new NotApplied();
                    }
                    return true;
                });
            } catch (NotApplied e) {
                return false;
            } catch (OwnTransactions.CommitUnknown e) {
                throw new EffectOutcomeUnknownException(e);
            }
        } catch (LateOperationException e) {
            throw new ChangedException(e.getMessage());
        } finally {
            part(joined);
        }
    }

    private void requireReady() {
        boolean ready = jdbc.sql("SELECT EXISTS (SELECT 1 FROM gas.installation_state WHERE mode = 'READY' "
                        + "AND installation_id = :i AND host_id = :h)").param("i", owner.binding().installationId())
                .param("h", owner.binding().hostId()).query(Boolean.class).single();
        if (!ready) {
            throw new EffectRefusedException("Refused: " + Refusal.INSTALLATION_NOT_READY);
        }
    }

    private void requireNoOtherInterval(UUID contentId, Collection<UUID> joined) {
        List<UUID> open = new ArrayList<>(openOn(contentId));
        open.removeAll(joined);
        if (!open.isEmpty()) {
            throw new RefusedException("Operations " + open + " on content " + contentId + " have an open interval");
        }
    }

    private List<UUID> openOn(UUID contentId) {
        return jdbc.sql("SELECT operation_id FROM gas.file_operation WHERE content_id = :c AND effect_interval_id IS NOT NULL")
                .param("c", contentId).query(UUID.class).list();
    }

    private final class ContentScope implements Scope {
        /** Null if no operation takes part. */
        private final LockedOperations locked;

        private ContentScope(LockedOperations locked) {
            this.locked = locked;
        }

        @Override
        public void requireTakingPart(Supplier<? extends Collection<UUID>> operations) {
            Collection<UUID> ids = operations.get();
            if (locked != null) {
                locked.require(ids);
            } else if (!ids.isEmpty()) {
                throw new ChangedException("Operations " + ids + " appeared after it was determined that there are none");
            }
        }

        @Override
        public void protection(SafeFiles.IoAction<?> action) throws IOException {
            if (lifecycle.stopped()) {
                throw new EffectRefusedException("Refused: the identity of this process is no longer admitted");
            }
            action.run();
        }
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
        public UUID operationId() {
            return interval.operationId();
        }

        @Override
        public boolean apply(String what, BooleanSupplier change) {
            beforeTransaction.at(what);
            return with(what, List.of(interval), change);
        }

        private boolean with(String what, List<EffectInterval> intervals, BooleanSupplier change) {
            try {
                return transaction(what, intervals, operations -> {
                    locked = operations;
                    return change.getAsBoolean();
                });
            } finally {
                locked = null;
            }
        }

        @Override
        public boolean applyWith(String what, Collection<UUID> others, BooleanSupplier change) {
            beforeTransaction.at(what);
            interval.requireOpen(what);
            List<EffectInterval> joined = join(others.stream().filter(id -> !id.equals(interval.operationId())).toList());
            try {
                List<EffectInterval> all = new ArrayList<>(joined);
                all.add(interval);
                return with(what, all, change);
            } catch (LateOperationException e) {
                throw new ChangedException(e.getMessage()); // rolled back
            } finally {
                part(joined);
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
            if (unsettled.isEmpty() && kept.isEmpty() && !died) {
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
