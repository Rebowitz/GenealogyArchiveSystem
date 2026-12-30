package org.genealogyarchive.data;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gate C increment C14, retained Group 7 obligation: the final inventory of statements in the product that write operation rows or their
 * events, or lock such a row, each with the way it is protected in the candidate. A new one has to be classified here.
 */
class OperationWriterInventoryTest {

    private static final Path SOURCES = Path.of("src/main/java/org/genealogyarchive");
    private static final Pattern WRITER = Pattern.compile(
            "(?is)(INSERT\\s+INTO|UPDATE|DELETE\\s+FROM|MERGE\\s+INTO|TRUNCATE(?:\\s+TABLE)?|COPY)\\s+(?:ONLY\\s+)?(?:gas\\.)?(file_operation(?:_event)?)\\b");
    /** The method around a statement; for the inventory only. */
    private static final Pattern METHOD = Pattern.compile("(?m)^    (?:(?:public|private|static|final) )*[\\w<>.,? \\[\\]]+ (\\w+)\\([^;]*?\\)(?: throws [\\w, ]+)? \\{");

    @Test
    void c14_inv_everyWriterOfOperationRowsIsKnown() throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(f, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*(\\*|//|/\\*).*$", "");
                Matcher m = WRITER.matcher(text);
                while (m.find()) {
                    String method = "?";
                    Matcher around = METHOD.matcher(text);
                    while (around.find() && around.start() < m.start()) {
                        method = around.group(1);
                    }
                    found.add(f.getFileName().toString().replace(".java", "") + "." + method + ": "
                            + m.group(1).toUpperCase(java.util.Locale.ROOT).replaceAll("\\s+", " ") + " " + m.group(2));
                }
            }
        }
        assertThat(found).containsExactlyInAnyOrder(INVENTORY);
    }

    private static final String[] INVENTORY = {
            // The row begins to exist, together with its first token when it is a received upload.
            "FileOperationRepository.insert: INSERT INTO file_operation",
            // Only within an effect transaction that holds the row and re-reads the token (EffectOwnership).
            "FileOperationRepository.heartbeat: UPDATE file_operation",
            "FileOperationRepository.transition: UPDATE file_operation",
            "FileOperationRepository.incrementAttempts: UPDATE file_operation",
            "FileOperationRepository.markStagingCleaned: UPDATE file_operation",
            "FileOperationRepository.markTargetCreated: UPDATE file_operation",
            "FileOperationRepository.releaseTarget: UPDATE file_operation",
            "FileOperationRepository.releaseTargetsAt: UPDATE file_operation",
            // With the row above; a note alone, as of a request to cancel, says nothing about effects.
            "FileOperationRepository.event: INSERT INTO file_operation_event",
            // Token-free by contract (s.5.4.1): single-row, outermost, conditional on RECEIVING; the second also on the grace period.
            "FileOperationRepository.renewReceiver: UPDATE file_operation",
            "FileOperationRepository.abandonStaleReceiving: UPDATE file_operation",
            // The token itself: begun and ended, conditional on what was read under the row lock.
            "EffectOwnership.setting: UPDATE file_operation",
            "EffectOwnership.release: UPDATE file_operation",
            // Offline maintenance, only with established storage exclusion, which no host implementation claims.
            "Maintenance.release: UPDATE file_operation",
            "Maintenance.release: INSERT INTO file_operation_event"
    };
}
