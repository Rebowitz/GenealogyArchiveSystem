package org.genealogyarchive.data.ownership;

import org.genealogyarchive.archive.ArchiveService;
import org.genealogyarchive.data.ownership.MaintenanceHost.Attempted;
import org.genealogyarchive.history.ChangeKinds;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.Collection;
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

        for (Map<String, String> r : all) {
            // What this host noted before the COMMIT is what must be there. Another host's attempts are not known here.
            recorded.apply(UUID.fromString(r.get("receipt_id"))).filter(t -> !t.receipt().equals(r))
                    .ifPresent(t -> problems.add("receipt " + r.get("receipt_id") + " is not the one attempted"));
            if (r.containsKey("archive_id") && !r.get("archive_id").equals(archive.map(UUID::toString).orElse(null))) {
                problems.add("receipt " + r.get("receipt_id") + " names archive " + r.get("archive_id"));
            }
        }

        List<Map<String, String>> initialized = all.stream().filter(r -> r.get("kind").equals("ARCHIVE_INITIALIZED")).toList();
        List<Map<String, String>> seeds = all.stream().filter(r -> r.get("kind").equals("SEED")).toList();
        if (seeds.size() != 1) {
            problems.add("there are " + seeds.size() + " SEED receipts");
            return problems;
        }
        List<String> attempts = succession(seeds.get(0), all, state, problems);
        boolean pristine = seeds.get(0).get("archive_state").equals("PRISTINE");
        if (initialized.size() != (pristine && archive.isPresent() ? 1 : 0) || !pristine && archive.isEmpty()
                || !initialized.isEmpty() && (!initialized.get(0).get("attempt_id").equals(seeds.get(0).get("attempt_id"))
                        || !newBinding(initialized.get(0)).equals(newBinding(seeds.get(0)))
                        || !initializationRecorded(UUID.fromString(initialized.get(0).get("archive_id"))))) {
            problems.add("the archive, its ARCHIVE_INITIALIZED receipt and its change history do not agree");
        }

        // SEED and the MIGRATED receipts follow one another without a gap, through versions that were really applied.
        List<String> history = jdbc.sql("SELECT version FROM gas.flyway_schema_history WHERE success AND version IS NOT NULL ORDER BY installed_rank")
                .query(String.class).list();
        List<Map<String, String>> checkpoints = checkpoints(all);
        String reached = null;
        int during = 0;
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
            int attempt = attempts.indexOf(r.get("attempt_id"));
            if (attempt < during) {
                problems.add(r.get("kind") + " receipt " + r.get("receipt_id") + " to " + to + " is of an earlier attempt than the one before it");
            }
            during = attempt;
        }
        return problems;
    }

    private record Binding(String installation, String host) {
    }

    private static Binding newBinding(Map<String, String> r) {
        return new Binding(r.get("new_installation_id"), r.get("new_host_id"));
    }

    /**
     * The attempts in their order, from the control migration to the present one. Each later one began by leaving the READY of the
     * one before, which therefore has its receipt, and it is the only one that did. All receipts belong to one of them, and the last
     * one, with the binding that the rebindings lead to, is what the installation state says. The receipts' times are not used:
     * they are of different hosts.
     */
    private static List<String> succession(Map<String, String> seed, List<Map<String, String>> all, Map<String, String> state, List<String> problems) {
        List<String> attempts = new ArrayList<>();
        Binding binding = newBinding(seed);
        String attempt = seed.get("attempt_id");
        while (attempt != null) {
            attempts.add(attempt);
            String present = attempt;
            List<Map<String, String>> ofThis = all.stream().filter(r -> r.get("attempt_id").equals(present)).toList();
            long origins = ofThis.stream().filter(r -> ORIGINS.contains(r.get("kind"))).count();
            if (origins != 1) {
                problems.add("attempt " + attempt + " has " + origins + " receipts of its beginning (SEED or ENTER_OFFLINE)");
            }
            Optional<Binding> bound = rebound(binding, ofThis.stream().filter(r -> r.get("kind").equals("REBIND")).toList());
            if (bound.isEmpty()) {
                problems.add("the REBIND receipts of attempt " + attempt + " do not follow one another from " + binding);
            }
            binding = bound.orElse(binding);
            List<Map<String, String>> next = all.stream().filter(r -> r.get("kind").equals("ENTER_OFFLINE") && present.equals(r.get("old_attempt_id"))).toList();
            if (next.size() > 1) {
                problems.add(next.size() + " attempts claim to follow attempt " + attempt);
            }
            List<Map<String, String>> ready = ofThis.stream().filter(r -> r.get("kind").equals("READY")).toList();
            boolean reached = !next.isEmpty() || state.get("mode").equals("READY");
            if (ready.size() != (reached ? 1 : 0)) {
                problems.add("attempt " + attempt + " has " + ready.size() + " READY receipts, although it " + (reached ? "was completed" : "is OFFLINE"));
            }
            if (next.isEmpty()) {
                String digest = ready.isEmpty() ? null : ready.get(0).get("ready_report_digest");
                if (!attempt.equals(state.get("maintenance_attempt_id")) || !Objects.equals(digest, state.get("ready_report_digest"))) {
                    problems.add("the receipts lead to attempt " + attempt + " with report " + digest + ", the installation state is " + state);
                }
            }
            attempt = next.isEmpty() ? null : next.get(0).get("attempt_id");
            if (attempts.contains(attempt)) {
                problems.add("attempt " + attempt + " follows itself");
                attempt = null;
            }
        }
        all.stream().map(r -> r.get("attempt_id")).distinct().filter(a -> !attempts.contains(a))
                .forEach(a -> problems.add("attempt " + a + " does not follow from the control migration"));
        if (!binding.equals(new Binding(state.get("installation_id"), state.get("host_id")))) {
            problems.add("the receipts bind the database to " + binding + ", the installation state is " + state);
        }
        return attempts;
    }

    /**
     * Where the rebindings of one attempt lead, each starting from the binding that the one before it made; empty if they do
     * not. If more than one order is possible, all end at the same binding.
     */
    private static Optional<Binding> rebound(Binding from, List<Map<String, String>> rebindings) {
        if (rebindings.isEmpty()) {
            return Optional.of(from);
        }
        for (Map<String, String> r : rebindings) {
            if (from.equals(new Binding(r.get("old_installation_id"), r.get("old_host_id")))) {
                Optional<Binding> end = rebound(newBinding(r), rebindings.stream().filter(other -> other != r).toList());
                if (end.isPresent()) {
                    return end;
                }
            }
        }
        return Optional.empty();
    }
}
