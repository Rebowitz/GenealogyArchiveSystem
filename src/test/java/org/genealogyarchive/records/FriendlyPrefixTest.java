package org.genealogyarchive.records;

import org.genealogyarchive.identity.FriendlyId;
import org.genealogyarchive.preservation.FileIdentifiers;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D3-07 compatibility check, pinned: the Phase 3 prefixes parse unambiguously under the existing allocator rules,
 * and the history filter's tokenization never reads one prefix as another.
 */
class FriendlyPrefixTest {

    @Test
    void phase3PrefixesParseUnambiguously() {
        assertThat(FriendlyId.parse("RP0001").prefix()).isEqualTo("RP");
        assertThat(FriendlyId.parse("R00001").prefix()).isEqualTo("R");
        assertThat(FriendlyId.parse("CS0001").prefix()).isEqualTo("CS");
        assertThat(FriendlyId.parse("CT00001").prefix()).isEqualTo("CT");
        assertThat(FriendlyId.parse("S00001").prefix()).isEqualTo("S");
        assertThat(new FriendlyId("R", 1842, 5).value()).isEqualTo("R01842");
        assertThat(new FriendlyId("RP", 7, 4).value()).isEqualTo("RP0007");
    }

    @Test
    void lookupsAcceptOnlyTheirOwnPrefix() {
        assertThat(RecordAccess.friendlyNumber(" r01842 ", "R")).hasValue(1842);
        assertThat(RecordAccess.friendlyNumber("RP0001", "R")).isEmpty();
        assertThat(RecordAccess.friendlyNumber("CS0001", "S")).isEmpty();
        assertThat(RecordAccess.friendlyNumber("CT00001", "S")).isEmpty();
        assertThat(RecordAccess.friendlyNumber("F00001", "R")).isEmpty();
    }

    @Test
    void historyTokenizationNeverReadsRpAsR() {
        assertThat(FileIdentifiers.referencesIn("see RP0001 and CS0002", "R").friendlyNumbers()).isEmpty();
        assertThat(FileIdentifiers.referencesIn("see R00003, RP0001", "R").friendlyNumbers()).containsExactly(3L);
    }

    /** D4-02: P (Person) beside the accepted RP and the planned PL (Place), M and MC. */
    @Test
    void phase4PersonPrefixParsesUnambiguously() {
        assertThat(FriendlyId.parse("P00127").prefix()).isEqualTo("P");
        assertThat(FriendlyId.parse("PL0001").prefix()).isEqualTo("PL");
        assertThat(new FriendlyId("P", 127, 5).value()).isEqualTo("P00127");
        assertThat(RecordAccess.friendlyNumber(" p00127 ", "P")).hasValue(127);
        assertThat(RecordAccess.friendlyNumber("P127", "P")).hasValue(127);
        for (String other : new String[] {"PL0001", "RP0001", "R00001", "M00001", "P", "P-1", "00127"}) {
            assertThat(RecordAccess.friendlyNumber(other, "P")).as(other).isEmpty();
        }
        assertThat(FileIdentifiers.referencesIn("see RP0001, PL0002 and P00003", "P").friendlyNumbers()).containsExactly(3L);
    }

    /** D4-02: PL (Place) beside P (Person). */
    @Test
    void phase4PlacePrefixParsesUnambiguously() {
        assertThat(new FriendlyId("PL", 12, 5).value()).isEqualTo("PL00012");
        assertThat(RecordAccess.friendlyNumber(" pl00012 ", "PL")).hasValue(12);
        assertThat(RecordAccess.friendlyNumber("PL12", "PL")).hasValue(12);
        for (String other : new String[] {"P00012", "RP0001", "L00012", "PL", "PL-1", "00012", "PLL0001"}) {
            assertThat(RecordAccess.friendlyNumber(other, "PL")).as(other).isEmpty();
        }
        assertThat(FileIdentifiers.referencesIn("see P00001, PL00002 and RP0003", "PL").friendlyNumbers()).containsExactly(2L);
    }
}
