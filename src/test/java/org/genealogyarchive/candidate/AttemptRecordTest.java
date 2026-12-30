package org.genealogyarchive.candidate;

import org.genealogyarchive.data.ownership.BackendId;
import org.genealogyarchive.data.ownership.MaintenanceHost.Attempted;
import org.genealogyarchive.data.ownership.MaintenanceHost.Exit;
import org.genealogyarchive.data.ownership.MaintenanceHost.Reopening;
import org.genealogyarchive.data.ownership.MaintenanceRefused;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C14: the durable attempt record. A process keeps its record until it ends, so what a later process would read is tested
 * on a copy.
 */
class AttemptRecordTest {

    private static final BackendId SESSION = new BackendId(4711, Instant.parse("2026-12-30T10:11:12.123456Z"));
    private static final Attempted OFFLINE = new Attempted(new UUID(1, 1), new UUID(1, 9), "ENTER_OFFLINE", Map.of("mode", "READY"),
            Map.of("mode", "OFFLINE", "text", "a b:c,d ä\n"), Map.of(), Map.of("executable", "sha256:00"));
    private static final Attempted READY = new Attempted(new UUID(1, 2), new UUID(1, 9), "READY", Map.of(), Map.of(), Map.of("x", ""), Map.of());

    @TempDir
    Path temp;
    private Path first;
    private Path elsewhere;
    private AttemptRecord record;
    private int copies;

    @BeforeEach
    void setUp() throws IOException {
        first = Files.createDirectory(temp.resolve("first"));
        elsewhere = Files.createDirectory(temp.resolve("elsewhere"));
        record = AttemptRecord.hold(first, new ExitWitness(elsewhere));
        record.session(SESSION);
        record.transition(OFFLINE);
        record.transition(READY);
        record.reopened(Reopening.values()[0]);
    }

    private String text() throws IOException {
        return Files.readString(first.resolve(AttemptRecord.FILE_NAME), StandardCharsets.US_ASCII);
    }

    private AttemptRecord later(String text) throws IOException {
        Path other = Files.createDirectory(temp.resolve("later" + copies++));
        Files.writeString(other.resolve(AttemptRecord.FILE_NAME), text, StandardCharsets.US_ASCII);
        return AttemptRecord.hold(other, new ExitWitness(elsewhere));
    }

    @Test
    void whatWasRecordedIsReadBack() throws IOException {
        AttemptRecord later = later(text());
        assertThat(later.sessions()).containsExactly(SESSION);
        assertThat(later.transition(OFFLINE.receiptId())).contains(OFFLINE);
        assertThat(later.exit()).contains(new Exit(READY, Set.of(Reopening.values()[0])));
        later.closeExit();
        assertThat(later.exit()).isEmpty();
        assertThatThrownBy(() -> later.reopened(Reopening.values()[0])).isInstanceOf(MaintenanceRefused.class);
    }

    @Test
    void onlyOneHasIt() {
        assertThatThrownBy(() -> AttemptRecord.hold(first, new ExitWitness(elsewhere))).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("in use");
        record.closeExit();
    }

    /** Cut anywhere in its last entry, as by a crash while it was written: the entry counts as never made, and writing goes on. */
    @Test
    void anIncompleteLastEntryIsDropped() throws IOException {
        String text = text();
        int last = text.lastIndexOf('\n', text.length() - 2) + 1;
        for (int cut : new int[] {last + 1, last + 9, text.length() - 1}) {
            AttemptRecord later = later(text.substring(0, cut));
            assertThat(later.exit()).contains(new Exit(READY, Set.of()));
            later.reopened(Reopening.values()[0]);
            assertThat(Files.readString(temp.resolve("later" + (copies - 1)).resolve(AttemptRecord.FILE_NAME))).isEqualTo(text);
        }
    }

    /** Finding 100-01: every line of these records is intact, and yet the exit in them has ended. */
    @Test
    void anExitThatEndedIsNotFoundAgainInAnEarlierRecord() throws IOException {
        String pending = text();
        assertThat(later(pending).exit()).as("a genuine interruption").isPresent();
        record.closeExit();
        String closed = text();
        assertThat(later(pending).exit()).as("the last entries are lost").isEmpty();
        assertThat(later(closed.substring(0, closed.length() - 3)).exit()).as("the closing entry is torn").isEmpty();
        assertThat(later("").exit()).isEmpty();
        assertThatThrownBy(() -> later(pending).reopened(Reopening.values()[0])).isInstanceOf(MaintenanceRefused.class);
    }

    /** A record that lost the exit still ends it: complete maintenance has begun, whatever is found later. */
    @Test
    void maintenanceThatFindsNoExitEndsItAllTheSame() throws IOException {
        String pending = text();
        AttemptRecord replacement = later("");
        assertThat(replacement.exit()).isEmpty();
        replacement.closeExit();
        assertThat(later(pending).exit()).isEmpty();
    }

    @Test
    void withoutItsWitnessAnExitGivesNoAuthority() throws IOException {
        Files.delete(elsewhere.resolve(ExitWitness.FILE_NAME));
        assertThat(later(text()).exit()).isEmpty();
        Files.writeString(elsewhere.resolve(ExitWitness.FILE_NAME), "another");
        assertThat(later(text()).exit()).isEmpty();
    }

    @Test
    void anythingElseThatIsNotAsWrittenIsRefused() throws IOException {
        List<String> lines = text().lines().toList();
        for (int i = 0; i < lines.size(); i++) {
            List<String> changed = new ArrayList<>(lines);
            char c = lines.get(i).charAt(9);
            changed.set(i, lines.get(i).substring(0, 9) + (c == '0' ? '1' : '0') + lines.get(i).substring(10));
            refused(changed);
            if (i < lines.size() - 1) {
                changed = new ArrayList<>(lines);
                changed.remove(i);
                refused(changed);
                changed.add(i + 1, lines.get(i));
                refused(changed);
            }
        }
    }

    private void refused(List<String> lines) {
        assertThatThrownBy(() -> later(String.join("\n", lines) + "\n")).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("damaged");
    }
}
