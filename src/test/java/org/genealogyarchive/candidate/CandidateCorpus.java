package org.genealogyarchive.candidate;

import org.genealogyarchive.migration.MigrationCorpus;
import org.genealogyarchive.migration.SchemaMigrator;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The candidate's migrations: the product's V0001 to V0025 and the control migration, each with exactly the bytes that
 * {@code candidate/corpus.sha256} names. That file approves them for development only; the product has no approved corpus.
 */
public final class CandidateCorpus {

    static final String APPROVAL = "candidate/corpus.sha256";
    /** The values the control migration takes. Only maintenance supplies them; whoever only looks at the schema names them. */
    private static final List<String> VALUES = List.of("gas_attempt_id", "gas_receipt_id", "gas_installation_id", "gas_host_id",
            "gas_archive_state", "gas_archive_id", "gas_database_identity", "gas_start_version", "gas_operator", "gas_freeze_statement",
            "gas_exclusion_statement", "gas_checkpoint_statement");

    private CandidateCorpus() {
    }

    static MigrationCorpus read() {
        ClassLoader loader = CandidateCorpus.class.getClassLoader();
        Map<String, String> approved = new TreeMap<>();
        try (var in = loader.getResourceAsStream(APPROVAL)) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                String[] f = line.strip().split(" +");
                approved.put(f[1], f[0]);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return MigrationCorpus.read(approved, loader, "db/migration/", "db/architecture-c/");
    }

    /** For inspection: a migration with these empty values could not commit. */
    static SchemaMigrator inspector(DataSource database) {
        return SchemaMigrator.admitted(database, read(), VALUES.stream().collect(Collectors.toMap(v -> v, v -> "")));
    }
}
