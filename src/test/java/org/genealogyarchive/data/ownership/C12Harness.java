package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.EffectOwnership.Acquired;
import org.genealogyarchive.data.ownership.EffectOwnership.Acquisition;
import org.genealogyarchive.data.ownership.EffectOwnership.Refusal;
import org.genealogyarchive.data.ownership.EffectOwnership.Refused;
import org.genealogyarchive.data.ownership.FormerOwnerExclusion.FormerProcess;
import org.genealogyarchive.files.PortableRelativePath;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The isolated assembly of Gate C increment C12: a process whose token names Linux, and a former one whose work it may take
 * over. What is known about the former process and its storage requests is scripted here, in the test sources only; nothing
 * observes a process, and no result is evidence about a host or a storage topology.
 */
abstract class C12Harness extends IsolatedPreservationHarness {

    static final String BOOT = "01234567-89ab-cdef-0123-456789abcdef";
    static final String NEW = "gas-pid/1;linux;boot=" + BOOT + ";pid=4242;ticks=987654";
    static final String FORMER = "gas-pid/1;linux;boot=" + BOOT + ";pid=3131;ticks=123456";

    static final String SECOND = FORMER.replace("pid=3131", "pid=3132");

    volatile FormerProcess formerProcess = FormerProcess.ABSENT;
    volatile boolean storageSettled = true;
    /** Runs while the former process is observed, that is after its token was read and before it is replaced. */
    volatile Runnable whileObserved = () -> { };

    /** Another process of the installation: its own admission, identity and services over the same database and storage. */
    record Peer(IsolatedPreservation services, OwnedOperationEffects effects, AdmittedEffects admitted, EffectOwner owner) {
    }

    @Override
    String process() {
        return NEW;
    }

    @Override
    FormerOwnerExclusion exclusion() {
        return new FormerOwnerExclusion() {
            @Override
            public FormerProcess observe(ProcessIdentity recorded) {
                whileObserved.run();
                return formerProcess;
            }

            @Override
            public boolean storageSettled(OwnerToken former) {
                return storageSettled;
            }
        };
    }

    Peer peer(String process) {
        EffectLifecycle its = new EffectLifecycle();
        admit(its, process);
        EffectOwner owner = owner(process);
        AdmittedEffects itsAdmitted = new AdmittedEffects(its, ds, Duration.ofSeconds(20), exclusion());
        OwnedOperationEffects itsEffects = new OwnedOperationEffects(itsAdmitted, its, owner, ds);
        return new Peer(over(ds, fx, itsEffects), itsEffects, itsAdmitted, owner);
    }

    /** The former process does {@code step} and dies at {@code point}: its tokens stay and nothing after the point runs. */
    Peer dies(Point point, java.util.function.Consumer<IsolatedPreservation> step) {
        return dies(FORMER, point, step);
    }

    /** The same for a process of its own, which takes over from the former one. */
    Peer dies(String process, Point point, java.util.function.Consumer<IsolatedPreservation> step) {
        Peer former = peer(process);
        fx.faults.arm(point, id -> {
            former.effects().died = true;
            throw new SimulatedCrash(point);
        });
        assertThatThrownBy(() -> step.accept(former.services())).isInstanceOf(SimulatedCrash.class);
        assertThat(former.effects().died).isTrue();
        return former;
    }

    /** The former process has an interval on the operation, and is gone. */
    UUID abandonedBy(Peer former, UUID id) {
        EffectInterval interval = ((Acquired) former.admitted().acquire(id, former.owner())).interval();
        former.admitted().withdraw(interval);
        return interval.token().interval();
    }

    UUID abandoned(UUID id) {
        return abandonedBy(peer(FORMER), id);
    }

    Refusal refusal(Acquisition a) {
        assertThat(a).isInstanceOf(Refused.class);
        return ((Refused) a).reason();
    }

    /** Records a token as it is, whoever would have written it. */
    void record(UUID id, UUID instance, String host, long pid, String process, UUID interval) {
        assertThat(sql.sql("""
                UPDATE gas.file_operation SET effect_owner_instance = :i, effect_owner_host = :h, effect_owner_pid = :p,
                       effect_owner_started_at = :s, effect_owner_process_id = :id, effect_interval_id = :interval
                 WHERE operation_id = :op
                """).param("i", instance).param("h", host).param("p", pid)
                .param("s", OffsetDateTime.ofInstant(Instant.parse("2026-12-24T08:00:00.5Z"), ZoneOffset.UTC)).param("id", process)
                .param("interval", interval).param("op", id).update()).isEqualTo(1);
    }

    List<String> reclaims(UUID id) {
        return details(id).stream().filter(d -> d.startsWith("EFFECT_OWNER_RECLAIMED")).toList();
    }

    List<String> details(UUID id) {
        return fx.preservation().context().operations().events(id).stream().map(e -> e.detail() == null ? "" : e.detail()).toList();
    }

    Path at(String location) {
        return PortableRelativePath.of(location).toNative(fx.volumeRoot);
    }
}
