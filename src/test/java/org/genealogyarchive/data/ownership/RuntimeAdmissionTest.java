package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.ControlStateReader.ControlState;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Admitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Check;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Expected;
import org.genealogyarchive.data.ownership.RuntimeAdmission.HostFacts;
import org.genealogyarchive.data.ownership.RuntimeAdmission.NotAdmitted;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Observed;
import org.genealogyarchive.data.ownership.RuntimeAdmission.Problem;
import org.genealogyarchive.migration.SchemaStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gate C increment C5: the predicates of contract s.10.3. All identities are synthetic. */
class RuntimeAdmissionTest {

    private static final UUID ARCHIVE = UUID.randomUUID();
    private static final String PROCESS = "gas-pid/1;windows;pid=4242;created=134112345678901234";

    /** A fact: a value, or an exception to throw. */
    private Object fence = Optional.empty();
    private Object host = "synthetic-host";
    private Object process = PROCESS;
    private Object schema = SchemaStatus.State.CURRENT;
    private Object state = Optional.of(new ControlState("READY", "synthetic-installation", "synthetic-host", ARCHIVE));

    @SuppressWarnings("unchecked")
    private static <T> T value(Object fact) {
        if (fact instanceof RuntimeException e) {
            throw e;
        }
        return (T) fact;
    }

    private RuntimeAdmission.Decision check() {
        HostFacts facts = new HostFacts() {
            @Override
            public Optional<String> fenceProblem() {
                return value(fence);
            }

            @Override
            public String hostId() {
                return value(host);
            }

            @Override
            public String processIdentity() {
                return value(process);
            }
        };
        Supplier<SchemaStatus> status = () -> new SchemaStatus(value(schema), "0026", List.of(), List.of());
        return new RuntimeAdmission(new Expected("synthetic-installation", ARCHIVE), facts, status, () -> value(state)).check();
    }

    private void assertRefused(boolean mismatch, Check... checks) {
        assertThat(check()).isInstanceOfSatisfying(NotAdmitted.class, n -> {
            assertThat(n.problems()).extracting(Problem::check).containsExactlyInAnyOrder(checks);
            assertThat(n.mismatch()).isEqualTo(mismatch);
        });
    }

    @Test
    void c5_admission_everythingEstablishedAndEqualIsAdmitted() {
        assertThat(check()).isEqualTo(new Admitted("synthetic-installation", "synthetic-host", ARCHIVE, PROCESS));
    }

    @Test
    void c5_admission_withoutTheFenceNothingElseIsAsked() {
        fence = Optional.of("not held");
        host = new IllegalStateException("asked");
        process = schema = state = new IllegalStateException("asked");
        assertRefused(true, Check.FENCE);
        fence = new IllegalStateException("unreadable");
        assertRefused(true, Check.FENCE);
    }

    @Test
    void c5_admission_eachUnestablishedHostFactRefusesWithoutBeingAMismatch() {
        for (Object unusable : new Object[] {null, "", "  ", new IllegalStateException("unreadable")}) {
            host = unusable;
            assertRefused(false, Check.HOST_IDENTIFIER);
            host = "synthetic-host";
            process = unusable;
            assertRefused(false, Check.PROCESS_IDENTITY);
            process = PROCESS;
        }
    }

    @ParameterizedTest
    @EnumSource(value = SchemaStatus.State.class, names = "CURRENT", mode = EnumSource.Mode.EXCLUDE)
    void c5_admission_onlyACurrentSchemaIsAccepted(SchemaStatus.State found) {
        schema = found;
        state = new IllegalStateException("read");
        assertRefused(found != SchemaStatus.State.UNAVAILABLE, Check.SCHEMA);
    }

    @Test
    void c5_admission_anUnavailableDatabaseRefusesWithoutBeingAMismatch() {
        state = new DataAccessResourceFailureException("connection lost");
        assertRefused(false, Check.INSTALLATION_STATE);
        schema = new DataAccessResourceFailureException("connection lost");
        assertRefused(false, Check.SCHEMA);
    }

    @Test
    void c5_admission_anyOtherRecordedStateIsAMismatch() {
        state = Optional.empty();
        assertRefused(true, Check.INSTALLATION_STATE);
        state = recorded("OFFLINE", "synthetic-installation", "synthetic-host", ARCHIVE);
        assertRefused(true, Check.INSTALLATION_MODE);
        state = recorded("READY", "Synthetic-installation", "synthetic-host", ARCHIVE);
        assertRefused(true, Check.INSTALLATION_BINDING);
        state = recorded("READY", "synthetic-installation", "another-host", ARCHIVE);
        assertRefused(true, Check.HOST_BINDING);
        state = recorded("READY", "synthetic-installation", "synthetic-host", UUID.randomUUID());
        assertRefused(true, Check.ARCHIVE_ID);
        state = recorded("READY", "synthetic-installation", "synthetic-host", null);
        assertRefused(true, Check.ARCHIVE_ID);
        state = recorded(null, null, null, null);
        assertRefused(true, Check.INSTALLATION_MODE, Check.INSTALLATION_BINDING, Check.HOST_BINDING, Check.ARCHIVE_ID);
    }

    @Test
    void c5_admission_aMismatchIsNotHiddenByAnUnestablishedFact() {
        host = new IllegalStateException("unreadable");
        state = recorded("OFFLINE", "synthetic-installation", "another-host", ARCHIVE);
        assertRefused(true, Check.HOST_IDENTIFIER, Check.INSTALLATION_MODE);
    }

    /** Finding 66-02: a refusal reports the identity facts that it did establish, and only those. */
    @Test
    void f66_02_aRefusalKeepsTheEstablishedIdentityFacts() {
        schema = new DataAccessResourceFailureException("connection lost");
        assertObserved("synthetic-host", PROCESS, null);
        schema = SchemaStatus.State.CURRENT;
        host = new IllegalStateException("unreadable");
        assertObserved(null, PROCESS, "synthetic-host");
        process = "";
        assertObserved(null, null, "synthetic-host");
        fence = Optional.of("not held");
        assertObserved(null, null, null);
    }

    private void assertObserved(String hostId, String processIdentity, String recordedHostId) {
        assertThat(check()).isInstanceOfSatisfying(NotAdmitted.class,
                n -> assertThat(n.observed()).isEqualTo(new Observed(hostId, processIdentity, recordedHostId)));
    }

    private static Optional<ControlState> recorded(String mode, String installation, String host, UUID archive) {
        return Optional.of(new ControlState(mode, installation, host, archive));
    }

    @Test
    void c5_admission_theExpectedIdentityHasNoDefault() {
        for (String installation : new String[] {null, "", " ", " x"}) {
            assertThatThrownBy(() -> new Expected(installation, ARCHIVE)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> new Expected("synthetic-installation", null)).isInstanceOf(NullPointerException.class);
    }
}
