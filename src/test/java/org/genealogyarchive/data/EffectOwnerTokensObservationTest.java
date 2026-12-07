package org.genealogyarchive.data;

import org.genealogyarchive.data.EffectOwnerTokens.BackendObservation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TEST-ONLY Gate B prototype (feasibility branch only). D4-40 FP-05 (GB-IR-04, contract T-2, Proof 2 (p)): the exact
 * own-backend decision on raw observations. Only "no backend with the PID", "a visible different start" and "a hidden
 * start under another login role" establish that the recorded backend is gone; every unavailable value keeps it present.
 */
class EffectOwnerTokensObservationTest {

    private static final long ME = 16_384;

    private static List<String[]> rows(String[]... r) {
        return List.of(r);
    }

    @Test
    void noBackendWithTheRecordedPidIsAbsence() {
        assertThat(EffectOwnerTokens.classifyObservation("1700000000000000", ME, List.of())).isEqualTo(BackendObservation.ABSENT);
    }

    @Test
    void theRecordedStartIsPresence() {
        assertThat(EffectOwnerTokens.classifyObservation("1700000000000000", ME, rows(new String[] {"1700000000000000", "16384"})))
                .isEqualTo(BackendObservation.PRESENT);
    }

    @Test
    void aVisibleDifferentStartIsAnotherBackend() {
        assertThat(EffectOwnerTokens.classifyObservation("1700000000000000", ME, rows(new String[] {"1700000000000001", "16384"})))
                .isEqualTo(BackendObservation.ABSENT);
    }

    /** The GB-IR-04 null-safety gap: start AND role unavailable must never read as absence. */
    @Test
    void aMatchingPidWithUnavailableStartAndUnavailableRoleStaysPresent() {
        assertThat(EffectOwnerTokens.classifyObservation("1700000000000000", ME, rows(new String[] {null, null})))
                .isEqualTo(BackendObservation.AMBIGUOUS_PRESENT);
    }

    @Test
    void aMatchingPidOfTheOwnRoleWithAHiddenStartStaysPresent() {
        assertThat(EffectOwnerTokens.classifyObservation("1700000000000000", ME, rows(new String[] {null, "16384"})))
                .isEqualTo(BackendObservation.AMBIGUOUS_PRESENT);
    }

    @Test
    void aHiddenStartUnderAnotherLoginRoleIsAnotherBackend() {
        assertThat(EffectOwnerTokens.classifyObservation("1700000000000000", ME, rows(new String[] {null, "99999"})))
                .isEqualTo(BackendObservation.ABSENT);
    }

    @Test
    void twoBackendsWithTheRecordedPidAreAmbiguous() {
        assertThat(EffectOwnerTokens.classifyObservation("1700000000000000", ME,
                rows(new String[] {"1700000000000001", "16384"}, new String[] {"1700000000000002", "16384"})))
                .isEqualTo(BackendObservation.AMBIGUOUS_PRESENT);
    }

    @Test
    void anUnrecordedStartNeverEstablishesAbsence() {
        assertThat(EffectOwnerTokens.classifyObservation(null, ME, List.of())).isEqualTo(BackendObservation.AMBIGUOUS_PRESENT);
    }
}
