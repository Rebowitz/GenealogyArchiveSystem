package org.genealogyarchive.data.ownership;

import org.genealogyarchive.archive.ArchiveService;
import org.genealogyarchive.data.ownership.MaintenanceHost.Attempted;
import org.genealogyarchive.history.ChangeKinds;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;

/**
 * What the maintenance receipts say, and whether they agree with one another, with the installation state and with the
 * migration history (contract s.7.3, s.7.4, s.9.2). It reads only. A receipt never proves a migration: the history does.
 */
final class MaintenanceEvidence {

    private static final Set<String> ORIGINS = Set.of("SEED", "ENTER_OFFLINE");

    private final JdbcClient jdbc;

    MaintenanceEvidence(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Values as they are compared: text, bytes as hexadecimal text, and nothing for a value that is not set. */
    static Map<String, String> texts(Map<String, ?> values) {
        Map<String, String> texts = new TreeMap<>();
        values.forEach((name, value) -> {
            if (value != null) {
                texts.put(name, value instanceof byte[] bytes ? HexFormat.of().formatHex(bytes) : value.toString());
            }
        });
        return texts;
    }

    /** Everything recorded in this receipt but its time; empty if there is none. */
    Map<String, String> receipt(UUID id) {
        List<Map<String, String>> found = read("WHERE receipt_id = '" + id + "'");
        return found.isEmpty() ? Map.of() : found.get(0);
    }

    private List<Map<String, String>> read(String which) {
        return jdbc.sql("SELECT * FROM gas.maintenance_receipt " + which).query((rs, n) -> {
            Map<String, Object> row = new TreeMap<>();
            for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                String column = rs.getMetaData().getColumnName(i);
                if (!column.equals("at")) {
                    row.put(column, rs.getObject(i));
                }
            }
            return texts(row);
        }).list();
    }

    /** Another receipt for what {@code t} was to do. Then it is not known who did it, whatever became of {@code t}. */
    boolean otherReceiptFor(Attempted t) {
        return read("WHERE kind = '" + t.kind() + "' AND attempt_id = '" + t.attemptId() + "'").stream()
                .anyMatch(r -> !r.get("receipt_id").equals(t.receiptId().toString())
                        && (!t.kind().equals("MIGRATED") || Objects.equals(r.get("final_version"), t.receipt().get("final_version")))
                        && (!t.kind().equals("REBIND") || List.of("old_installation_id", "old_host_id", "new_installation_id", "new_host_id")
                                .stream().allMatch(c -> Objects.equals(r.get(c), t.receipt().get(c)))));
    }

    /** Whether the initialization of this archive is in the change history, which is written in the same transaction. */
    boolean initializationRecorded(UUID archive) {
        return jdbc.sql("SELECT count(*) FROM gas.change_history WHERE object_type = :t AND object_id = :a AND change_kind = :k")
                .param("t", ArchiveService.OBJECT_TYPE).param("a", archive).param("k", ChangeKinds.CREATED).query(Long.class).single() == 1;
    }

    /** The version up to which the receipts account for the history. Meaningful only without {@link #problems}. */
    String accountedVersion() {
        List<Map<String, String>> checkpoints = checkpoints(read(""));
        return checkpoints.get(checkpoints.size() - 1).get("final_version");
    }

    private static List<Map<String, String>> checkpoints(Collection<Map<String, String>> receipts) {
        return receipts.stream().filter(r -> Set.of("SEED", "MIGRATED").contains(r.get("kind")))
                .sorted(java.util.Comparator.comparing(r -> Integer.parseInt(r.get("final_version")))).toList();
    }

    /**
     * Every contradiction. Missing MIGRATED receipts at the end are none: they are reconciled from the validated history.
     *
     * @param state    the installation state, as in an {@link Attempted}
     * @param recorded what this host has noted under a receipt ID, if anything
     */
    List<String> problems(Map<String, String> state, Optional<UUID> archive, Function<UUID, Optional<Attempted>> recorded) {
        List<String> problems = new ArrayList<>();
        List<Map<String, String>> all = read("");
        String attempt = state.get("maintenance_attempt_id");

        // Each attempt began exactly once, by the control migration or by leaving READY.
        Set<String> attempts = new HashSet<>(List.of(attempt));
        all.forEach(r -> {
            attempts.add(r.get("attempt_id"));
            if (r.get("kind").equals("ENTER_OFFLINE")) {
                attempts.add(r.get("old_attempt_id"));
            }
        });
        for (String a : attempts) {
            long origins = all.stream().filter(r -> r.get("attempt_id").equals(a) && ORIGINS.contains(r.get("kind"))).count();
            if (origins != 1) {
                problems.add("attempt " + a + " has " + origins + " receipts of its beginning (SEED or ENTER_OFFLINE)");
            }
        }
        List<Map<String, String>> ofThis = all.stream().filter(r -> r.get("attempt_id").equals(attempt)).toList();
        if (state.get("mode").equals("OFFLINE")
                && (state.containsKey("ready_report_digest") || ofThis.stream().anyMatch(r -> r.get("kind").equals("READY")))) {
            problems.add("attempt " + attempt + " is OFFLINE although it has reached READY");
        }
        for (Map<String, String> r : all) {
            // What this host noted before the COMMIT is what must be there. Another host's attempts are not known here.
            recorded.apply(UUID.fromString(r.get("receipt_id"))).filter(t -> !t.receipt().equals(r))
                    .ifPresent(t -> problems.add("receipt " + r.get("receipt_id") + " is not the one attempted"));
            if (r.containsKey("archive_id") && !r.get("archive_id").equals(archive.map(UUID::toString).orElse(null))) {
                problems.add("receipt " + r.get("receipt_id") + " names archive " + r.get("archive_id"));
            }
        }

        // The binding is what the control migration or a rebinding made it; in an attempt that rebound, one of its own.
        List<Map<String, String>> bindings = all.stream().filter(r -> Set.of("SEED", "REBIND").contains(r.get("kind"))).toList();
        List<Map<String, String>> own = bindings.stream().filter(ofThis::contains).toList();
        if ((own.isEmpty() ? bindings : own).stream().noneMatch(r -> r.get("new_installation_id").equals(state.get("installation_id"))
                && r.get("new_host_id").equals(state.get("host_id")))) {
            problems.add("no receipt binds the database to installation " + state.get("installation_id") + " on host " + state.get("host_id"));
        }

        List<Map<String, String>> initialized = all.stream().filter(r -> r.get("kind").equals("ARCHIVE_INITIALIZED")).toList();
        List<Map<String, String>> seeds = all.stream().filter(r -> r.get("kind").equals("SEED")).toList();
        if (seeds.size() != 1) {
            problems.add("there are " + seeds.size() + " SEED receipts");
            return problems;
        }
        boolean pristine = seeds.get(0).get("archive_state").equals("PRISTINE");
        if (initialized.size() != (pristine && archive.isPresent() ? 1 : 0) || !pristine && archive.isEmpty()
                || !initialized.isEmpty() && (!initialized.get(0).get("attempt_id").equals(seeds.get(0).get("attempt_id"))
                        || !initializationRecorded(UUID.fromString(initialized.get(0).get("archive_id"))))) {
            problems.add("the archive, its ARCHIVE_INITIALIZED receipt and its change history do not agree");
        }

        // SEED and the MIGRATED receipts follow one another without a gap, through versions that were really applied.
        List<String> history = jdbc.sql("SELECT version FROM gas.flyway_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank")
                .query(String.class).list();
        List<Map<String, String>> checkpoints = checkpoints(all);
        String reached = null;
        for (Map<String, String> r : checkpoints) {
            String from = r.get("start_version");
            String to = r.get("final_version");
            boolean follows = r.get("kind").equals("SEED") ? reached == null && (from.equals("none") || history.contains(from)
                    && history.indexOf(from) < history.indexOf(to)) : from.equals(reached) && history.indexOf(from) < history.indexOf(to);
            if (!follows || !history.contains(to)) {
                problems.add(r.get("kind") + " receipt " + r.get("receipt_id") + " from " + from + " to " + to
                        + " does not follow from the migration history, which reaches " + (history.isEmpty() ? "nothing" : history.get(history.size() - 1)));
            }
            reached = to;
        }
        return problems;
    }
}
