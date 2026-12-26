package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.EffectLifecycle.EffectsStoppedException;
import org.genealogyarchive.data.ownership.EffectLifecycle.Registration;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Admitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Check;
import org.genealogyarchive.data.ownership.RuntimeAdmission.NotAdmitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Problem;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gate C increment C5, OD-4: latch and controlled exit (contract s.10.3). All identities are synthetic. */
class EffectLifecycleTest {

    private static final Admitted ADMITTED = new Admitted("synthetic-installation", "synthetic-host", UUID.randomUUID(), "p");
    private static final NotAdmitted MISMATCH = new NotAdmitted(List.of(new Problem(Check.HOST_BINDING, true, "other host")));
    private static final NotAdmitted UNAVAILABLE = new NotAdmitted(List.of(new Problem(Check.SCHEMA, false, "no database")));
    private static final Duration SHORT = Duration.ofMillis(120);
    private static final Duration LONG = Duration.ofSeconds(30);

    private final EffectLifecycle lifecycle = new EffectLifecycle();
    private final AtomicInteger exits = new AtomicInteger();

    private void assertStartRefused() {
        assertThatThrownBy(() -> lifecycle.start("work")).isInstanceOf(EffectsStoppedException.class);
    }

    @Test
    void c5_latch_nothingStartsBeforeAnAdmission() {
        assertStartRefused();
        assertThatThrownBy(() -> lifecycle.helper("copy")).isInstanceOf(EffectsStoppedException.class);
        lifecycle.apply(UNAVAILABLE);
        assertStartRefused();
        lifecycle.apply(ADMITTED);
        lifecycle.start("work").close();
        lifecycle.helper("copy").close();
    }

    @Test
    void c5_latch_anUnavailableFactSuspendsNewWorkOnlyUntilTheNextAdmission() {
        lifecycle.apply(ADMITTED);
        lifecycle.apply(UNAVAILABLE);
        assertThat(lifecycle.stopped()).isFalse();
        assertStartRefused();
        lifecycle.helper("finishing an open interval").close();
        lifecycle.apply(ADMITTED);
        lifecycle.start("work").close();
    }

    @Test
    void c5_latch_aMismatchIsFinal() {
        lifecycle.apply(ADMITTED);
        lifecycle.apply(MISMATCH);
        lifecycle.apply(ADMITTED);
        assertThat(lifecycle.stopped()).isTrue();
        assertStartRefused();
        assertThatThrownBy(() -> lifecycle.helper("copy")).isInstanceOf(EffectsStoppedException.class);
    }

    @Test
    void c5_latch_anotherAdmittedIdentityIsAMismatch() {
        lifecycle.apply(ADMITTED);
        lifecycle.apply(new Admitted("synthetic-installation", "rebound-host", ADMITTED.archiveId(), "p"));
        assertThat(lifecycle.stopped()).isTrue();
    }

    @Test
    void c5_exit_onlyAfterAMismatch() {
        lifecycle.apply(ADMITTED);
        assertThatThrownBy(() -> lifecycle.exitWhenQuiet(SHORT, exits::incrementAndGet)).isInstanceOf(IllegalStateException.class);
        assertThat(exits).hasValue(0);
    }

    @Test
    void c5_exit_waitsForEveryRegisteredThread() throws Exception {
        lifecycle.apply(ADMITTED);
        CountDownLatch working = new CountDownLatch(2);
        CountDownLatch owner = new CountDownLatch(1);
        CountDownLatch helper = new CountDownLatch(1);
        Thread a = worker(working, owner, true);
        Thread b = worker(working, helper, false);
        working.await();
        lifecycle.apply(MISMATCH);
        assertThat(lifecycle.exitWhenQuiet(SHORT, exits::incrementAndGet)).isFalse();
        owner.countDown();
        a.join();
        assertThat(lifecycle.exitWhenQuiet(SHORT, exits::incrementAndGet)).as("the helper still works").isFalse();
        assertThat(exits).hasValue(0);
        helper.countDown();
        assertThat(lifecycle.exitWhenQuiet(LONG, () -> {
            assertThat(b.isAlive()).as("the helper never closed its registration, so only its end counts").isFalse();
            exits.incrementAndGet();
        })).isTrue();
        assertThat(exits).hasValue(1);
    }

    /** One worker closes its registration, the other dies without doing so; both count as ended. */
    private Thread worker(CountDownLatch working, CountDownLatch end, boolean closes) {
        return Thread.ofPlatform().start(() -> {
            Registration r = closes ? lifecycle.start("interval") : lifecycle.helper("copy");
            working.countDown();
            try {
                end.await();
            } catch (InterruptedException e) {
                return;
            }
            if (closes) {
                r.close();
            }
        });
    }

    @Test
    void c5_exit_startsAsSoonAsTheLastRegistrationIsClosed() throws Exception {
        lifecycle.apply(ADMITTED);
        Registration r = lifecycle.start("interval"); // this thread stays alive: closing is what counts
        lifecycle.apply(MISMATCH);
        Thread.ofPlatform().start(r::close);
        assertThat(lifecycle.exitWhenQuiet(LONG, exits::incrementAndGet)).isTrue();
        assertThat(exits).hasValue(1);
    }
}
