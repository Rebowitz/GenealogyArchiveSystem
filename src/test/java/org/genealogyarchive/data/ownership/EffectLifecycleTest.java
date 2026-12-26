package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.EffectLifecycle.EffectsStoppedException;
import org.genealogyarchive.data.ownership.EffectLifecycle.Registration;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Admitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Check;
import org.genealogyarchive.data.ownership.RuntimeAdmission.NotAdmitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Observed;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Problem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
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

    /** OD-4 supplement C, D: authorizations before the mismatch stand, those after it are refused, and it is never lifted. */
    @Test
    void a69_theMismatchRefusesEveryLaterCommitmentAuthorization() {
        lifecycle.apply(ADMITTED);
        lifecycle.requireNotStopped("commit of one transaction");
        lifecycle.requireNotStopped("commit of another");
        lifecycle.apply(UNAVAILABLE);
        lifecycle.requireNotStopped("commit of an open interval");
        lifecycle.apply(MISMATCH);
        lifecycle.apply(ADMITTED);
        assertThatThrownBy(() -> lifecycle.requireNotStopped("late commit")).isInstanceOf(EffectsStoppedException.class);
        assertStartRefused();
    }

    /** Supplement E: what contradicts the admitted identity is recorded while the database has not answered yet. */
    @ParameterizedTest
    @CsvSource({"other,p,true", "synthetic-host,other,true", "synthetic-host,p,false"})
    void a69_aChangedHostOrProcessIsRecordedBeforeTheDatabaseIsAsked(String hostId, String processIdentity, boolean changed) {
        lifecycle.apply(ADMITTED);
        AtomicInteger asked = new AtomicInteger();
        RuntimeAdmission.HostFacts facts = new RuntimeAdmission.HostFacts() {
            @Override
            public Optional<String> fenceProblem() {
                return Optional.empty();
            }

            @Override
            public String hostId() {
                return hostId;
            }

            @Override
            public String processIdentity() {
                return processIdentity;
            }
        };
        lifecycle.check(new RuntimeAdmission(new RuntimeAdmission.Expected("synthetic-installation", ADMITTED.archiveId()), facts,
                () -> {
                    asked.incrementAndGet();
                    assertThat(lifecycle.stopped()).as("during the database query").isEqualTo(changed);
                    throw new IllegalStateException("no database");
                }, Optional::empty));
        assertThat(asked).hasValue(1);
        assertThat(lifecycle.stopped()).isEqualTo(changed);
    }

    private static NotAdmitted incomplete(String hostId, String processIdentity, String recordedHostId) {
        return new NotAdmitted(UNAVAILABLE.problems(), new Observed(hostId, processIdentity, recordedHostId));
    }

    /** Finding 66-02: one established contradiction is enough, whatever else could not be established. */
    @ParameterizedTest
    @CsvSource({"other,p,", "other,,", ",other,synthetic-host", ",other,", ",p,other", ",,other"})
    void f66_02_aContradictionInAnIncompleteCheckIsFinal(String hostId, String processIdentity, String recordedHostId)
            throws Exception {
        lifecycle.apply(ADMITTED);
        Registration open = lifecycle.start("interval");
        lifecycle.apply(incomplete(hostId, processIdentity, recordedHostId));
        assertThat(lifecycle.stopped()).isTrue();
        lifecycle.apply(ADMITTED);
        assertThat(lifecycle.stopped()).as("a later matching check does not lift it").isTrue();
        assertThatThrownBy(() -> lifecycle.requireNotStopped("commit")).isInstanceOf(EffectsStoppedException.class);
        assertStartRefused();
        assertThat(lifecycle.exitWhenQuiet(SHORT, exits::incrementAndGet)).isFalse();
        open.close();
        assertThat(lifecycle.exitWhenQuiet(LONG, exits::incrementAndGet)).isTrue();
        assertThat(exits).hasValue(1);
    }

    @ParameterizedTest
    @CsvSource({",,", "synthetic-host,,", ",p,synthetic-host", "synthetic-host,p,"})
    void f66_02_anIncompleteCheckWithoutAContradictionOnlySuspends(String hostId, String processIdentity, String recordedHostId) {
        lifecycle.apply(ADMITTED);
        lifecycle.apply(incomplete(hostId, processIdentity, recordedHostId));
        assertThat(lifecycle.stopped()).isFalse();
        lifecycle.requireNotStopped("the commit of an open interval");
        assertStartRefused();
        lifecycle.apply(ADMITTED);
        lifecycle.start("work").close();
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
