package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository.NewOperation;
import org.genealogyarchive.data.LockSequence;
import org.genealogyarchive.data.OperationLocks.LockingSession;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Test-only (D4-51, Gate C increments C9, C11, C12): {@link OperationEffects} over the accepted {@link AdmittedEffects}. It is a test
 * source because the product may not depend on effect ownership ({@code ArchitectureTest}). There is no fallback: without
 * admission, the control schema, or a token that is free or can be reclaimed, nothing starts.
 */
public final class OwnedOperationEffects implements OperationEffects {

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

    /**
     * One request to change something in storage, and where. That a later one at the same place returned says nothing about this one, so it is
     * remembered by itself (GAS-P4-045).
     */
    private static final class Request {
        private final List<Path> places;

        private Request(Path... places) {
            this.places = List.of(places);
        }

        @Override
        public String toString() {
            return places.toString();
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
    /** Runs in the transaction of {@link #beginCreating}, after its work and before its COMMIT. */
    volatile Runnable duringCreation = () -> { };
    volatile BeforeStorage beforeStorage = (operation, subject) -> { };
    volatile BeforeDurability beforeDurability = (operation, path) -> { };
    /**
     * Negative control: forgets failed durability as the code reviewed by Assignment 80 did (80-01: a later success at the same
     * path was enough; 80-02: the creation of directories was not tracked).
     */
    volatile boolean forgetsFailedDurability;
    /**
     * Negative control: takes each operation's advisory lock in a database session of its own, as the code reviewed by
     * Assignment 90 did (90-01). Otherwise all operations of one piece of work share one.
     */
    volatile boolean oneSessionEach;

    public OwnedOperationEffects(AdmittedEffects effects, EffectLifecycle lifecycle, EffectOwner owner, DataSource dataSource) {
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
    private Acquisition take(LockingSession shared, UUID operationId) {
        LockingSession session = oneSessionEach ? effects.session() : shared;
        Acquisition a = effects.acquire(session, operationId, owner);
        return a instanceof Refused r && r.reason() == Refusal.ALREADY_OWNED ? effects.reclaim(session, operationId, owner) : a;
    }

    @Override
    public Optional<Work> begin(UUID operationId) {
        LockingSession session = effects.session();
        Acquisition a = take(session, operationId);
        if (a instanceof Refused r && r.reason() != Refusal.INSTALLATION_NOT_READY && r.reason() != Refusal.NO_SUCH_OPERATION) {
            LOG.info("Operation {} is not worked on: {}", operationId, r.reason());
            return Optional.empty();
        }
        return Optional.of(new OwnedWork(session, acquired(operationId, a)));
    }

    @Override
    public Work beginReceiving(NewOperation operation, String detail) {
        LockingSession session = effects.session();
        return new OwnedWork(session, acquired(operation.operationId(),
                effects.acquireInserting(session, operation, detail, owner)));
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
    public Work beginCreating(String what, UUID operationId, Collection<UUID> others, Consumer<Creation> change) {
        beforeTransaction.at(what);
        LockingSession session = effects.session();
        List<EffectInterval> joined = join(session, others);
        try {
            EffectInterval created = effects.<Void>create(oneSessionEach ? effects.session() : session, what, joined, operationId, owner, (operations, creation) -> {
                change.accept(new Creation() {
                    @Override
                    public void insert(NewOperation operation, String detail) {
                        creation.insert(operation, detail);
                    }

                    @Override
                    public void requireTakingPart(Supplier<? extends Collection<UUID>> concerned) {
                        operations.require(concerned.get());
                    }

                    @Override
                    public void protection(SafeFiles.IoAction<?> action) {
                        throw new IllegalStateException("The creation of an operation changes no object");
                    }
                });
                duringCreation.run();
                return null;
            }).interval();
            OwnedWork work = new OwnedWork(session, created);
            joined.forEach(i -> work.held.put(i.operationId(), i));
            return work;
        } catch (RuntimeException e) {
            giveUp(joined);
            throw e instanceof LateOperationException ? new ChangedException(e.getMessage()) : e;
        }
    }

    /**
     * Acquires or reclaims each operation, in UUID order, with all their advisory locks in {@code session}.
     *
     * @throws RefusedException if one of them carries a token or is busy; what was acquired is given up again
     */
    private List<EffectInterval> join(LockingSession session, Collection<UUID> operations) {
        List<EffectInterval> joined = new ArrayList<>();
        try {
            for (UUID id : LockSequence.ordered(operations)) {
                Acquisition a = take(session, id);
                if (a instanceof Refused r && r.reason() != Refusal.INSTALLATION_NOT_READY) {
                    throw new RefusedException("Operation " + id + " may be in progress elsewhere: " + r.reason());
                }
                joined.add(acquired(id, a));
            }
            return joined;
        } catch (RuntimeException e) {
            giveUp(joined);
            throw e;
        }
    }

    /** Nothing but the transaction was done under these intervals, so they end with it, unless its outcome is unknown. */
    private void giveUp(List<EffectInterval> joined) {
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
        List<EffectInterval> joined = join(effects.session(), unfinished);
        AtomicBoolean unsettled = new AtomicBoolean();
        try {
            if (!joined.isEmpty()) {
                return transaction(what, joined, operations -> {
                    requireNoOtherInterval(contentId, unfinished);
                    return change.test(new ContentScope(operations, unsettled));
                });
            }
            try (EffectLifecycle.Registration registration = lifecycle.start(what)) {
                return contentTransactions.<Boolean>execute(what, status -> {
                    requireReady();
                    requireNoOtherInterval(contentId, unfinished);
                    if (!change.test(new ContentScope(null, unsettled))) {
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
            if (unsettled.get()) {
                LOG.warn("Operations {} keep their tokens for recovery: a change of protection on content {} did not return",
                        joined.stream().map(EffectInterval::operationId).toList(), contentId);
                joined.forEach(effects::withdraw);
            } else {
                giveUp(joined);
            }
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
        private final AtomicBoolean unsettled;

        private ContentScope(LockedOperations locked, AtomicBoolean unsettled) {
            this.locked = locked;
            this.unsettled = unsettled;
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
            boolean returned = false;
            try {
                action.run();
                returned = true;
            } finally {
                if (!returned) {
                    unsettled.set(true);
                }
            }
        }
    }

    /** Work under one or more intervals: that of its own operation and those of the operations taking part. */
    private final class OwnedWork implements Work {
        /** Holds the advisory locks of all operations of this work, on one connection. */
        private final LockingSession session;
        private final EffectInterval interval;
        private final Map<UUID, EffectInterval> held = new LinkedHashMap<>();
        /** Those that have not returned. Nothing settles them within this interval. */
        private final List<Request> unsettled = new ArrayList<>();
        /** Failed durability, failed changes of protection, and effects not recorded or not known; nothing settles them within this interval. */
        private final List<String> kept = new ArrayList<>();
        private LockedOperations locked;

        private OwnedWork(LockingSession session, EffectInterval interval) {
            this.session = session;
            this.interval = interval;
            this.held.put(interval.operationId(), interval);
        }

        @Override
        public UUID operationId() {
            return interval.operationId();
        }

        @Override
        public Optional<UUID> alsoTake(Collection<UUID> others) {
            requireAuthority();
            List<EffectInterval> taken = new ArrayList<>();
            for (UUID id : LockSequence.ordered(others)) {
                if (held.containsKey(id)) {
                    continue;
                }
                try {
                    Acquisition a = take(session, id);
                    if (a instanceof Refused r && r.reason() != Refusal.INSTALLATION_NOT_READY) {
                        LOG.info("Operation {} does not take part: {}", id, r.reason());
                        giveUp(taken);
                        return Optional.of(id);
                    }
                    taken.add(acquired(id, a));
                } catch (RuntimeException e) {
                    giveUp(taken);
                    throw e;
                }
            }
            taken.forEach(i -> held.put(i.operationId(), i));
            return Optional.empty();
        }

        @Override
        public Work part(UUID operationId) {
            if (!held.containsKey(operationId)) {
                throw new IllegalStateException("Operation " + operationId + " does not take part in this work");
            }
            return new Part(this, operationId);
        }

        @Override
        public boolean apply(String what, BooleanSupplier change) {
            beforeTransaction.at(what);
            return with(what, List.copyOf(held.values()), change);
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
            List<EffectInterval> joined = join(session, others.stream().filter(id -> !held.containsKey(id)).toList());
            try {
                List<EffectInterval> all = new ArrayList<>(joined);
                all.addAll(held.values());
                return with(what, all, change);
            } catch (LateOperationException e) {
                throw new ChangedException(e.getMessage()); // rolled back
            } finally {
                giveUp(joined);
            }
        }

        @Override
        public void requireTakingPart(Supplier<? extends Collection<UUID>> operations) {
            locked.require(operations.get());
        }

        @Override
        public <T> T storage(Path subject, SafeFiles.IoAction<T> action) throws IOException {
            return storage(interval.operationId(), subject, new Request(subject), action);
        }

        @Override
        public <T> T storage(Path from, Path to, SafeFiles.IoAction<T> action) throws IOException {
            return storage(interval.operationId(), to, new Request(from, to), action);
        }

        /**
         * GAS-P4-045: an error that storage returned does not show that nothing was done or will still be done, whatever its kind and
         * whatever is seen at the path. The one exception is a single request that says so itself: an exclusive creation of this very
         * object that found something there. It settles nothing but itself.
         */
        private <T> T storage(UUID operationId, Path subject, Request request, SafeFiles.IoAction<T> action) throws IOException {
            requireAuthority();
            unsettled.add(request);
            try {
                beforeStorage.at(operationId, subject);
                T result = action.run();
                unsettled.remove(request);
                if (forgetsFailedDurability) {
                    unsettled.removeIf(r -> r.places.contains(subject));
                }
                return result;
            } catch (SafeFiles.NothingCreatedException e) {
                if (subject.toString().equals(e.getFile())) {
                    unsettled.remove(request);
                }
                throw e;
            } finally {
                if (forgetsFailedDurability && Files.isDirectory(subject)) {
                    unsettled.remove(request);
                }
            }
        }

        private void durable(UUID operationId, Path path, SafeFiles.IoAction<?> action) throws IOException {
            boolean established = false;
            try {
                beforeDurability.at(operationId, path);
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
            force(interval.operationId(), file, channel);
        }

        private void force(UUID operationId, Path file, FileChannel channel) throws IOException {
            durable(operationId, file, () -> {
                channel.force(true);
                return null;
            });
        }

        @Override
        public void flushNames(Path directory) throws IOException {
            flushNames(interval.operationId(), directory);
        }

        private void flushNames(UUID operationId, Path directory) throws IOException {
            durable(operationId, directory, () -> {
                SafeFiles.flushDirectory(directory);
                return null;
            });
        }

        @Override
        public void settleContent(Path file) throws IOException {
            settleContent(interval.operationId(), file);
        }

        private void settleContent(UUID operationId, Path file) throws IOException {
            durable(operationId, file, () -> {
                SafeFiles.forceExisting(file, e -> unrecorded(file));
                return null;
            });
        }

        @Override
        public void protection(SafeFiles.IoAction<?> action) throws IOException {
            requireAuthority();
            boolean returned = false;
            try {
                action.run();
                returned = true;
            } finally {
                if (!returned) {
                    kept.add("a change of protection did not return");
                }
            }
        }

        private void requireAuthority() {
            held.values().forEach(i -> i.requireOpen("a change of the filesystem"));
            if (lifecycle.stopped()) {
                throw new EffectRefusedException("Refused: the identity of this process is no longer admitted");
            }
        }

        @Override
        public void unrecorded(Path subject) {
            kept.add("not recorded or not known: " + subject);
        }

        /** All or none: what is unsettled may concern any of the operations. */
        @Override
        public void close() {
            boolean settled = unsettled.isEmpty() && kept.isEmpty() && !died;
            if (!settled) {
                LOG.warn("Operations {} keep their tokens for recovery; unsettled: {}; {}", held.keySet(), unsettled, kept);
            }
            for (EffectInterval i : held.values()) {
                if (settled) {
                    try {
                        if (!(effects.release(i) instanceof Released)) {
                            LOG.warn("The release of operation {} is not established", i.operationId());
                        }
                        continue;
                    } catch (RuntimeException e) {
                        LOG.warn("Operation {} keeps its token for recovery: {}", i.operationId(), e.getMessage());
                    }
                }
                effects.withdraw(i);
            }
        }
    }

    /** The same work acting on an operation that takes part; it has no authority and no memory of its own. */
    private record Part(OwnedWork whole, UUID operationId) implements Work {
        @Override
        public Optional<UUID> alsoTake(Collection<UUID> others) {
            return whole.alsoTake(others);
        }

        @Override
        public Work part(UUID other) {
            return whole.part(other);
        }

        @Override
        public boolean apply(String what, BooleanSupplier change) {
            return whole.apply(what, change);
        }

        @Override
        public boolean applyWith(String what, Collection<UUID> others, BooleanSupplier change) {
            return whole.applyWith(what, others, change);
        }

        @Override
        public void requireTakingPart(Supplier<? extends Collection<UUID>> operations) {
            whole.requireTakingPart(operations);
        }

        @Override
        public <T> T storage(Path subject, SafeFiles.IoAction<T> action) throws IOException {
            return whole.storage(operationId, subject, new Request(subject), action);
        }

        @Override
        public <T> T storage(Path from, Path to, SafeFiles.IoAction<T> action) throws IOException {
            return whole.storage(operationId, to, new Request(from, to), action);
        }

        @Override
        public void force(Path file, FileChannel channel) throws IOException {
            whole.force(operationId, file, channel);
        }

        @Override
        public void flushNames(Path directory) throws IOException {
            whole.flushNames(operationId, directory);
        }

        @Override
        public void settleContent(Path file) throws IOException {
            whole.settleContent(operationId, file);
        }

        @Override
        public void protection(SafeFiles.IoAction<?> action) throws IOException {
            whole.protection(action);
        }

        @Override
        public void unrecorded(Path subject) {
            whole.unrecorded(subject);
        }

        @Override
        public void close() {
            // Ends with the whole.
        }
    }
}
