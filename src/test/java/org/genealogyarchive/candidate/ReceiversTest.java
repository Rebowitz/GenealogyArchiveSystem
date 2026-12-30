package org.genealogyarchive.candidate;

import org.genealogyarchive.candidate.EffectsInProgress.Receivers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Finding 100-04: four connections are always left; a pool that cannot leave them receives nothing. */
class ReceiversTest {

    @ParameterizedTest
    @CsvSource({"1, 0", "2, 0", "4, 0", "5, 1", "10, 6", "12, 8"})
    void capacity(int connections, int receivers) {
        Receivers r = Receivers.of(connections);
        assertThat(r.capacity()).isEqualTo(receivers);
        assertThat(r.free().availablePermits()).isEqualTo(receivers);
    }
}
