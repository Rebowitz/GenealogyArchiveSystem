package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.QuarantineRepository;
import org.genealogyarchive.files.InvalidPortablePathException;
import org.genealogyarchive.files.ManagedVolume;
import org.genealogyarchive.files.PortableRelativePath;
import org.genealogyarchive.preservation.OperationState;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Historical admission (contract s.8, D4-32): whether every inherited operation, generation, location owner, quarantine entry
 * and unresolved object is explained by an accepted writer, and no two independent identities share a physical location. It
 * reads the records only. It changes nothing, looks at no file, and proposes no repair; one finding refuses READY for the whole
 * archive.
 *
 * <p>Every row must match exactly one producer classification and pass all consistency checks that apply (s.8.3); what is not
 * listed is {@link Kind#UNPROVED}. Then come the conflict checks (s.8.4). What the records cannot tell (s.8.6) is whether a row
 * of a writer's shape really came from that writer; that is the accepted assumption R39-T.
 */
final class HistoricalAdmission {

    enum Kind {
        /** No accepted writer explains the row, or it contradicts the records it belongs to. */
        UNPROVED,
        /** An operation that can still act uses a location that something else uses too. */
        UNSAFE_ACTIVE,
        /** Which identity an object belongs to cannot be decided from the records. */
        UNSAFE_AMBIGUOUS
    }

    record Finding(Kind kind, String subject, String detail) {
    }

    /** @param rows how many rows of each class were classified */
    record Result(Map<String, Integer> rows, List<Finding> findings) {
        boolean admitted() {
            return findings.isEmpty();
        }
    }

    private record Content(UUID id, UUID volume, String state, UUID creator) {
    }

    private record Generation(UUID content, int number, UUID volume, String path, String state, String quarantinePath, UUID operation) {
        String subject() {
            return "generation " + number + " of content " + content;
        }
    }

    private record Operation(UUID id, String kind, OperationState state, String outcome, String blocked, UUID volume, UUID content,
                             Integer generation, String path, boolean created, String quarantinePath, Long expectedSize) {
        String subject() {
            return kind + " operation " + id;
        }

        boolean is(OperationState... any) {
            return List.of(any).contains(state);
        }

        boolean writer() {
            return !kind.equals("DESTROY");
        }

        /** Its result is recorded as a generation; the retained target is history. */
        boolean produced() {
            return is(OperationState.COMMITTED, OperationState.COMPLETED) && ("NEW_CONTENT".equals(outcome) || "REPAIRED".equals(outcome));
        }

        /** AU-7: it can still create its target, or holds it. */
        boolean ableOrHolding() {
            return created || path != null && (is(OperationState.PROMOTING, OperationState.WAITING_FOR_VOLUME)
                    || is(OperationState.BLOCKED) && !Set.of("COLLISION", "STAGING_INVALID").contains(blocked));
        }
    }

    private record Owner(UUID volume, String path, String kind, UUID operation, UUID content, Integer generation) {
        String subject() {
            return "owner row of " + path;
        }
    }

    private record Moved(UUID id, UUID volume, UUID operation, UUID content, String source, String destination, String reason, String state,
                         String detail, Long size, Long modified, String sha256, String basis) {
        String subject() {
            return "quarantine entry " + id;
        }

        boolean ownCopy() {
            return Set.of("PARTIAL_COPY", "UNVERIFIED_COPY", "CANCELLED_COPY").contains(reason);
        }
    }

    private record Unresolved(UUID id, UUID volume, String path, UUID content, Integer generation, UUID operation, String kind,
                              boolean open, Long size, String sha256, boolean attested, String resolution) {
        String subject() {
            return "unresolved object " + id;
        }
    }

    /** What an original's path says: {@code originalPath(content, generation)}. */
    private record Original(UUID content, int generation) {
    }

    private static final Pattern ORIGINAL = Pattern.compile(".*/([0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12})(?:\\.g([1-9][0-9]{0,8}))?");

    private final Map<UUID, Content> contents = new LinkedHashMap<>();
    private final Map<UUID, Operation> operations = new LinkedHashMap<>();
    private final Map<UUID, List<Generation>> generations = new LinkedHashMap<>();
    private final List<Owner> owners;
    private final List<Moved> moved;
    private final List<Unresolved> unresolved;
    /** An archive has many generations, operations and owners: these are looked up, not searched. */
    private final Map<String, List<Owner>> ownersOf = new HashMap<>();
    private final Set<String> generationLocations = new HashSet<>();
    private final Map<UUID, Set<UUID>> operationsNaming = new HashMap<>();
    private final List<Finding> findings = new ArrayList<>();
    /** AU-8: every reference to a location, and which of them are known to mean the same object. */
    private final Map<String, String> sameAs = new HashMap<>();
    private final Map<String, Set<String>> references = new LinkedHashMap<>();

    /** @param jdbc in one read-only REPEATABLE READ transaction of the caller, so that all rows are of one snapshot */
    static Result examine(JdbcClient jdbc) {
        return new HistoricalAdmission(jdbc).run();
    }

    private HistoricalAdmission(JdbcClient jdbc) {
        jdbc.sql("SELECT content_id, volume_id, state, created_by_operation FROM gas.file_content").query((rs, n) -> new Content(
                rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3), rs.getObject(4, UUID.class)))
                .list().forEach(c -> contents.put(c.id, c));
        jdbc.sql("""
                SELECT operation_id, kind, state, outcome, blocked_reason, volume_id, content_id, target_generation, target_path,
                       target_created, quarantine_path, expected_size FROM gas.file_operation
                """).query((rs, n) -> new Operation(rs.getObject(1, UUID.class), rs.getString(2), OperationState.valueOf(rs.getString(3)),
                rs.getString(4), rs.getString(5), rs.getObject(6, UUID.class), rs.getObject(7, UUID.class), rs.getObject(8, Integer.class),
                rs.getString(9), rs.getBoolean(10), rs.getString(11), rs.getObject(12, Long.class)))
                .list().forEach(o -> operations.put(o.id, o));
        jdbc.sql("""
                SELECT content_id, generation, volume_id, storage_path, state, quarantine_path, operation_id
                  FROM gas.file_content_generation ORDER BY content_id, generation
                """).query((rs, n) -> new Generation(rs.getObject(1, UUID.class), rs.getInt(2), rs.getObject(3, UUID.class), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getObject(7, UUID.class)))
                .list().forEach(g -> generations.computeIfAbsent(g.content, c -> new ArrayList<>()).add(g));
        owners = jdbc.sql("SELECT volume_id, path, owner_kind, operation_id, content_id, generation FROM gas.physical_location_owner")
                .query((rs, n) -> new Owner(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getObject(4, UUID.class),
                        rs.getObject(5, UUID.class), rs.getObject(6, Integer.class))).list();
        moved = jdbc.sql("""
                SELECT quarantine_id, volume_id, operation_id, content_id, source_path, quarantine_path, reason, state, detail,
                       source_size, source_modified_micros, source_sha256, evidence_basis FROM gas.quarantine_object
                """).query((rs, n) -> new Moved(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getObject(3, UUID.class),
                rs.getObject(4, UUID.class), rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9),
                rs.getObject(10, Long.class), rs.getObject(11, Long.class), rs.getString(12), rs.getString(13))).list();
        unresolved = jdbc.sql("""
                SELECT unresolved_id, volume_id, path, content_id, generation, operation_id, kind, status = 'OPEN', observed_size,
                       observed_sha256, attested_at IS NOT NULL, resolution FROM gas.unresolved_object
                """).query((rs, n) -> new Unresolved(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3),
                rs.getObject(4, UUID.class), rs.getObject(5, Integer.class), rs.getObject(6, UUID.class), rs.getString(7), rs.getBoolean(8),
                rs.getObject(9, Long.class), rs.getString(10), rs.getBoolean(11), rs.getString(12))).list();
        owners.forEach(w -> ownersOf.computeIfAbsent(w.operation != null ? "operation " + w.operation : w.content + " " + w.generation,
                k -> new ArrayList<>()).add(w));
        generations.values().forEach(all -> all.forEach(g -> generationLocations.add(g.volume + " " + g.path)));
        operations.values().forEach(o -> naming(o.id, o.content, o.path));
        moved.forEach(q -> naming(q.operation, q.content, q.source));
        unresolved.forEach(u -> naming(u.operation, u.content, u.path));
    }

    private void naming(UUID operation, UUID content, String path) {
        if (content != null) {
            operationsNaming.computeIfAbsent(content, c -> new HashSet<>()).add(operation);
        }
        if (path != null) {
            parse(path).ifPresent(o -> operationsNaming.computeIfAbsent(o.content, c -> new HashSet<>()).add(operation));
        }
    }

    private Result run() {
        reference();
        generations.values().forEach(all -> all.forEach(this::generation));
        contents.values().forEach(this::generationSet);
        operations.values().forEach(this::operation);
        owners.forEach(this::owner);
        moved.forEach(this::moved);
        unresolved.forEach(this::unresolvedObject);
        ability();
        aliases();
        Map<String, Integer> rows = new LinkedHashMap<>();
        rows.put("contents", contents.size());
        rows.put("generations", generations.values().stream().mapToInt(List::size).sum());
        rows.put("operations", operations.size());
        rows.put("owners", owners.size());
        rows.put("quarantine entries", moved.size());
        rows.put("unresolved objects", unresolved.size());
        return new Result(rows, List.copyOf(findings));
    }

    // ---- AU-1: generations ----------------------------------------------------------------------------------------------

    private void generation(Generation g) {
        Content x = contents.get(g.content);
        Operation creator = operations.get(g.operation);
        boolean initial = creator.kind.equals("INGEST") && creator.id.equals(x.creator) && "NEW_CONTENT".equals(creator.outcome);
        boolean later = creator.kind.equals("REPAIR") && "REPAIRED".equals(creator.outcome) && g.number > initialGeneration(x);
        require(initial != later && creator.produced() && g.content.equals(creator.content)
                && Integer.valueOf(g.number).equals(creator.generation), g.subject(), "it was not created by the ingest or a committed repair of its content");
        require(g.path.equals(original(g.content, g.number)) && g.volume.equals(x.volume), g.subject(), "its location is not the constructed one");
        if (g.state.equals("UNRESOLVED")) {
            require(unresolved.stream().anyMatch(u -> u.open && g.content.equals(u.content) && Integer.valueOf(g.number).equals(u.generation)
                    && u.volume.equals(g.volume) && u.path.equals(g.path)), g.subject(), "no open unresolved object records its location");
        }
        if (g.quarantinePath != null) {
            List<Moved> to = moved.stream().filter(q -> q.volume.equals(g.volume) && q.destination.equals(g.quarantinePath)).toList();
            require(to.size() == 1 && g.content.equals(to.get(0).content) && Set.of("QUARANTINED", "REMOVED").contains(to.get(0).state),
                    g.subject(), "its quarantine location is not that of a settled move of its content");
        }
        require(ownersOf.getOrDefault(g.content + " " + g.number, List.of()).size() == 1,
                g.subject(), "it does not have exactly one owner row");
    }

    private int initialGeneration(Content x) {
        return of(x.id).stream().filter(g -> g.operation.equals(x.creator)).mapToInt(Generation::number).findFirst().orElse(Integer.MAX_VALUE);
    }

    private void generationSet(Content x) {
        List<Generation> all = of(x.id);
        long current = all.stream().filter(g -> g.state.equals("CURRENT")).count();
        boolean destroyed = x.state.equals("DESTROYED");
        require(!all.isEmpty() && (destroyed ? all.stream().allMatch(g -> g.state.equals("DESTROYED")) : current == 1),
                "content " + x.id, "being " + x.state + ", it has generations " + all.stream().map(Generation::state).toList());
        require(all.stream().filter(g -> g.operation.equals(x.creator)).count() == 1, "content " + x.id, "it has no initial generation of its ingest");
    }

    // ---- AU-2: operations -------------------------------------------------------------------------------------------------

    private void operation(Operation o) {
        Content x = o.content == null ? null : contents.get(o.content);
        Original target = o.path == null ? null : parse(o.path).orElse(null);
        String s = o.subject();
        if (o.kind.equals("DESTROY")) {
            require(x != null && o.path == null && o.generation == null && !o.created
                    && o.is(OperationState.CLEANUP_PENDING, OperationState.CLEANUP_INCOMPLETE, OperationState.COMPLETED),
                    s, "it is no destruction of a recorded content");
            pointer(o);
            return;
        }
        require((o.path == null) == (o.generation == null) && (o.path == null || target != null && o.volume != null
                && target.generation == o.generation), s, "its target is not a constructed location");
        require(!o.created || o.path != null, s, "it claims a target it does not name");
        boolean committed = o.is(OperationState.COMMITTED, OperationState.COMPLETED);
        require(committed == (o.outcome != null), s, "outcome " + o.outcome + " in state " + o.state);
        require(!o.is(OperationState.PROMOTING, OperationState.PROMOTED, OperationState.WAITING_FOR_VOLUME) || o.path != null,
                s, "in state " + o.state + " it has no target");
        require(!o.is(OperationState.CLEANUP_PENDING, OperationState.CLEANUP_INCOMPLETE), s, "state " + o.state + " is not of its kind");
        if (o.kind.equals("REPAIR")) {
            require(x != null, s, "it repairs no recorded content");
            require(x == null || target == null || target.content.equals(o.content) && x.volume.equals(o.volume), s, "its target is not of its content");
            require(!committed || "REPAIRED".equals(o.outcome) && producedGeneration(o), s, "it did not produce the generation it names");
        } else if (!committed) {
            require(o.path == null ? o.content == null : target != null && target.content.equals(o.content) && x == null,
                    s, "its private plan names a recorded content or another location");
            privateIdentity(o, o.content);
        } else if ("NEW_CONTENT".equals(o.outcome)) {
            require(x != null && o.id.equals(x.creator) && producedGeneration(o), s, "it did not produce the content it names");
        } else {
            require("SHARED_CONTENT".equals(o.outcome) && x != null && !o.id.equals(x.creator) && !o.created
                    && (target == null || !contents.containsKey(target.content)), s, "it shares no recorded content");
            privateIdentity(o, target == null ? null : target.content);
        }
        require(!committed || !o.created, s, "it still claims its target after its commit");
        if (o.created && o.path != null) {
            require(ownersOf.getOrDefault("operation " + o.id, List.of()).stream().anyMatch(w -> w.volume.equals(o.volume) && w.path.equals(o.path)),
                    s, "it claims its target without an owner row");
        }
        pointer(o);
    }

    private boolean producedGeneration(Operation o) {
        return of(o.content).stream().anyMatch(g -> g.operation.equals(o.id) && Integer.valueOf(g.number).equals(o.generation)
                && g.volume.equals(o.volume) && g.path.equals(o.path));
    }

    /** s.8.4 (2): the UUID of an ingest that recorded no content belongs to that ingest alone. */
    private void privateIdentity(Operation o, UUID planned) {
        if (planned != null && !Set.of(o.id).containsAll(operationsNaming.getOrDefault(planned, Set.of()))) {
            findings.add(new Finding(Kind.UNSAFE_AMBIGUOUS, o.subject(), "its private content " + planned + " is used by another operation's record"));
        }
    }

    /** Reference consistency only: null, or the destination of a settled own-copy move of this operation. */
    private void pointer(Operation o) {
        require(o.quarantinePath == null || moved.stream().anyMatch(q -> q.operation.equals(o.id) && q.destination.equals(o.quarantinePath)
                && !q.state.equals("INTENDED") && (q.reason.equals("PARTIAL_COPY")
                        || q.reason.equals("CANCELLED_COPY") && o.is(OperationState.CANCELLED))),
                o.subject(), "its quarantine location is not that of a settled move of its own copy");
    }

    /** AU-7. */
    private void ability() {
        List<Operation> able = operations.values().stream().filter(o -> o.writer() && o.ableOrHolding() && o.generation != null).toList();
        Map<String, Operation> first = new HashMap<>();
        for (Operation o : able) {
            Operation other = first.putIfAbsent(o.content + " " + o.generation, o);
            if (other != null) {
                active(o.subject(), "it plans the same generation as operation " + other.id);
            }
            if (o.kind.equals("REPAIR") && of(o.content).stream().anyMatch(g -> g.number == o.generation)) {
                active(o.subject(), "it plans a generation that is recorded already");
            }
        }
    }

    // ---- AU-3: the owner ledger, from the row to its identity; the other direction is above ------------------------------------

    private void owner(Owner w) {
        if (w.kind.equals("GENERATION")) {
            require(of(w.content).stream().anyMatch(g -> Integer.valueOf(g.number).equals(w.generation) && g.volume.equals(w.volume)
                    && g.path.equals(w.path)), w.subject(), "it names no generation stored there");
        } else {
            Operation o = operations.get(w.operation);
            require(o.created && w.volume.equals(o.volume) && w.path.equals(o.path), w.subject(), "operation " + o.id + " does not claim that location");
            require(!generationLocations.contains(w.volume + " " + w.path),
                    w.subject(), "an operation owns the location of a generation");
        }
    }

    // ---- AU-5, AU-6: quarantine entries -----------------------------------------------------------------------------------

    private void moved(Moved q) {
        Operation o = operations.get(q.operation);
        Original source = parse(q.source).orElse(null);
        String prefix = quarantine(q.operation, "");
        String suffix = q.destination.startsWith(prefix) ? q.destination.substring(prefix.length()) : "?";
        boolean absent = q.size == null && q.modified == null && q.sha256 == null;
        boolean trusted = !q.basis.equals("UNTRUSTED");
        // UNTRUSTED entries carry whatever was recorded before V0019. A trusted one identifies its object, or records that there was none.
        require(!trusted || q.size != null && q.sha256 != null
                        || absent && (!q.state.equals("INTENDED") || q.detail != null && q.detail.startsWith(QuarantineRepository.ABSENT_AT_INTENT)),
                q.subject(), "its evidence is incomplete");
        switch (q.reason) {
            case "PARTIAL_COPY", "UNVERIFIED_COPY", "CANCELLED_COPY" -> {
                String allowed = switch (q.reason) {
                    case "PARTIAL_COPY" -> "partial-[0-9]{1,9}";
                    case "UNVERIFIED_COPY" -> "unverified-copy-[0-9]{1,9}";
                    default -> "cancelled";
                };
                require(o.writer() && q.volume.equals(o.volume) && source != null && source.content.equals(q.content) && suffix.matches(allowed)
                                && (q.content.equals(o.content) || o.kind.equals("INGEST") && !contents.containsKey(q.content))
                                && !q.basis.equals("ADMINISTRATOR_ATTESTED"),
                        q.subject(), "no move of a copy of its operation has this form");
                require(!q.reason.equals("PARTIAL_COPY") || q.size == null || o.expectedSize == null || q.size <= o.expectedSize,
                        q.subject(), "the partial copy is larger than what was received");
            }
            case "ATTESTED_OBJECT" -> {
                Unresolved u = unresolved.stream().filter(r -> suffix.equals("att-" + r.id.toString().replace("-", ""))).findFirst().orElse(null);
                require(u != null && u.volume.equals(q.volume) && u.path.equals(q.source) && u.operation.equals(q.operation) && u.attested
                                && Objects.equals(u.content, q.content) && q.basis.equals("ADMINISTRATOR_ATTESTED")
                                && (absent || Objects.equals(u.size, q.size) && Objects.equals(u.sha256, q.sha256))
                                && (!q.state.equals("INTENDED") || u.open) && (!q.state.equals("QUARANTINED") || "QUARANTINED".equals(u.resolution)),
                        q.subject(), "it is not bound to the attested object it names");
            }
            case "DAMAGED_GENERATION" -> require(q.content != null && of(q.content).stream().anyMatch(g -> g.volume.equals(q.volume)
                            && g.path.equals(q.source) && (!q.state.equals("INTENDED") || g.state.equals("QUARANTINE_PENDING")))
                            && suffix.matches("[a-z0-9-]{1,40}") && q.content.equals(o.content),
                    q.subject(), "it moves no superseded generation of its content");
            default -> require(false, q.subject(), "unknown reason " + q.reason);
        }
        if (q.state.equals("INTENDED")) {
            claimants(q.subject(), q.volume, q.source, q.ownCopy() ? q.operation : null, q.content);
            for (Unresolved u : unresolved) {
                if (u.open && u.volume.equals(q.volume) && u.path.equals(q.source) && !q.reason.equals("ATTESTED_OBJECT")
                        && !(u.kind.equals("OPERATION_COPY") && u.operation.equals(q.operation))) {
                    ambiguous(q.subject(), "its source is also recorded as " + u.subject());
                }
            }
        }
    }

    /** s.8.4 (1), AU-4 (b), AU-5: who else claims the location of something unsettled. {@code own} may, if it is not null. */
    private void claimants(String subject, UUID volume, String path, UUID own, UUID content) {
        for (Owner w : owners) {
            if (!w.volume.equals(volume) || !key(w.path).equals(key(path))) {
                continue;
            }
            if (w.kind.equals("OPERATION") && !w.operation.equals(own) && !operations.get(w.operation).state.isFinal()) {
                active(subject, "unfinished operation " + w.operation + " claims " + path);
            } else if (w.kind.equals("GENERATION") && !w.content.equals(content)) {
                ambiguous(subject, "another content's generation is stored at " + path);
            }
        }
    }

    // ---- AU-4: unresolved objects ------------------------------------------------------------------------------------------

    private void unresolvedObject(Unresolved u) {
        List<String> roles = roles(u);
        require(roles.size() == 1, u.subject(), roles.isEmpty() ? "no accepted writer records " + u.kind + " like this" : "several writers would explain it: " + roles);
        if (!u.open) {
            return;
        }
        claimants(u.subject(), u.volume, u.path, null, u.content);
        operations.values().stream().filter(o -> o.writer() && !o.created && !o.state.isFinal() && o.ableOrHolding() && u.volume.equals(o.volume)
                && key(o.path).equals(key(u.path))).forEach(o -> active(u.subject(), "operation " + o.id + " still plans to write there"));
    }

    private List<String> roles(Unresolved u) {
        Operation o = operations.get(u.operation);
        Original at = parse(u.path).orElse(null);
        List<String> roles = new ArrayList<>();
        Generation g = u.generation == null ? null : of(u.content).stream().filter(x -> x.number == u.generation).findFirst().orElse(null);
        boolean atGeneration = g != null && g.volume.equals(u.volume) && g.path.equals(u.path);
        boolean sameVolume = u.volume.equals(o.volume);
        if (o.writer() && sameVolume && u.kind.equals("OPERATION_COPY") && u.generation == null && at != null) {
            Content named = contents.get(at.content);
            if (targeted(o, u) && (u.content != null ? at.content.equals(u.content) && u.content.equals(o.content)
                    : o.kind.equals("INGEST") && (named == null || named.creator.equals(o.id)))) {
                roles.add("own copy");
            }
        }
        if (o.kind.equals("REPAIR") && u.content != null && u.content.equals(o.content) && atGeneration
                && Set.of("DAMAGED_COPY", "OBJECT_AT_VACATED_LOCATION").contains(u.kind)) {
            roles.add("supersession");
        }
        if (o.kind.equals("DESTROY") && u.content != null && u.content.equals(o.content)) {
            boolean explained = switch (u.kind) {
                case "OPERATION_COPY" -> u.generation == null && writersTargets(u);
                case "CURRENT_COPY" -> atGeneration && (!u.open || g.state.equals("CURRENT"));
                case "DAMAGED_COPY" -> atGeneration && (!u.open || Set.of("QUARANTINE_PENDING", "UNRESOLVED").contains(g.state));
                case "QUARANTINED_COPY" -> u.generation == null && (of(u.content).stream().anyMatch(x -> x.volume.equals(u.volume) && u.path.equals(x.quarantinePath))
                        || moved.stream().anyMatch(q -> q.volume.equals(u.volume) && u.content.equals(q.content) && q.destination.equals(u.path)));
                case "OBJECT_AT_VACATED_LOCATION" -> u.generation != null ? atGeneration && (!u.open || g.state.equals("CURRENT"))
                        : writersTargets(u) || of(u.content).stream().anyMatch(x -> x.volume.equals(u.volume) && x.path.equals(u.path) && !x.state.equals("CURRENT"))
                                || moved.stream().anyMatch(q -> q.volume.equals(u.volume) && u.content.equals(q.content)
                                        && (q.source.equals(u.path) || q.destination.equals(u.path) && q.state.equals("REMOVED")));
                default -> false;
            };
            if (explained) {
                roles.add("destruction");
            }
        }
        return roles;
    }

    /**
     * W1: the location was a target of the operation, by a record that says so: the operation itself, or its own-copy quarantine
     * entry, whose source is the target at that time (W_Q) and which is examined by itself. A path that merely has the form of one,
     * or that nothing else claims, says nothing; what an earlier target was is then not known, and that is refused (s.8.6).
     */
    private boolean targeted(Operation o, Unresolved u) {
        return u.path.equals(o.path) || moved.stream().anyMatch(q -> q.ownCopy() && q.operation.equals(o.id) && q.volume.equals(u.volume)
                && q.source.equals(u.path));
    }

    private boolean writersTargets(Unresolved u) {
        return operations.values().stream().anyMatch(w -> w.writer() && u.content.equals(w.content) && u.volume.equals(w.volume) && u.path.equals(w.path));
    }

    // ---- AU-8: one location, one identity ----------------------------------------------------------------------------------

    /** Enters every reference, and joins those which the records themselves relate (rules 1 to 6). */
    private void reference() {
        for (Operation o : operations.values()) {
            if (o.path != null) {
                enter("target of " + o.subject(), o.volume, o.path);
                // Rules 2 and 5, and the recorded association of s.5.10.6: rows an operation wrote about its own copy.
                join("target of " + o.subject(), "copy of " + o.id + " at " + o.path);
            }
            if (o.quarantinePath != null) {
                enter("quarantine location of " + o.subject(), o.volume, o.quarantinePath);
                join("quarantine location of " + o.subject(), "quarantined by " + o.id + " at " + o.quarantinePath);
            }
        }
        for (Generation g : generations.values().stream().flatMap(List::stream).toList()) {
            String stored = "content " + g.content + " at " + g.path;
            enter(g.subject(), g.volume, g.path);
            join(g.subject(), stored);
            Operation creator = operations.get(g.operation);
            if (g.path.equals(creator.path) && creator.produced()) {
                join(stored, "copy of " + creator.id + " at " + g.path);
            }
            if (g.quarantinePath != null) {
                enter("quarantined " + g.subject(), g.volume, g.quarantinePath);
                join("quarantined " + g.subject(), "content " + g.content + " quarantined at " + g.quarantinePath);
            }
        }
        for (Owner w : owners) {
            enter(w.subject(), w.volume, w.path);
            join(w.subject(), w.kind.equals("OPERATION") ? "copy of " + w.operation + " at " + w.path : "content " + w.content + " at " + w.path);
        }
        for (Moved q : moved) {
            enter("source of " + q.subject(), q.volume, q.source);
            if (q.ownCopy()) {
                join("source of " + q.subject(), "copy of " + q.operation + " at " + q.source);
            } else if (q.reason.equals("DAMAGED_GENERATION")) {
                join("source of " + q.subject(), "content " + q.content + " at " + q.source);
            }
            enter("destination of " + q.subject(), q.volume, q.destination);
            join("destination of " + q.subject(), "quarantined by " + q.operation + " at " + q.destination);
            if (q.content != null) {
                join("destination of " + q.subject(), "content " + q.content + " quarantined at " + q.destination);
            }
        }
        for (Unresolved u : unresolved) {
            enter(u.subject(), u.volume, u.path);
            Operation o = operations.get(u.operation);
            List<String> roles = roles(u);
            if (roles.contains("own copy")) {
                join(u.subject(), "copy of " + o.id + " at " + u.path);
            } else if (u.content != null && !roles.isEmpty()) {
                // Rule 4: what a supersession or destruction found is whatever the content's own records place there.
                join(u.subject(), "content " + u.content + " at " + u.path);
                join(u.subject(), "content " + u.content + " quarantined at " + u.path);
                operations.values().stream().filter(w -> w.writer() && u.content.equals(w.content) && u.path.equals(w.path) && u.volume.equals(w.volume))
                        .forEach(w -> join(u.subject(), "copy of " + w.id + " at " + u.path));
                moved.stream().filter(q -> u.content.equals(q.content) && q.volume.equals(u.volume) && q.source.equals(u.path))
                        .forEach(q -> join(u.subject(), "source of " + q.subject()));
            }
            moved.stream().filter(q -> q.reason.equals("ATTESTED_OBJECT") && q.source.equals(u.path) && q.volume.equals(u.volume)
                    && q.destination.equals(quarantine(u.operation, "att-" + u.id.toString().replace("-", ""))))
                    .forEach(q -> join(u.subject(), "source of " + q.subject()));
        }
    }

    private void aliases() {
        references.forEach((location, all) -> {
            Map<String, String> classes = new LinkedHashMap<>();
            all.forEach(r -> classes.putIfAbsent(root(r), r));
            if (classes.size() > 1) {
                ambiguous("location " + location, "independent records name it: " + classes.values());
            }
        });
    }

    private void enter(String reference, UUID volume, String path) {
        String location = volume + " " + key(path);
        references.computeIfAbsent(location, l -> new HashSet<>()).add(reference);
    }

    private void join(String a, String b) {
        sameAs.put(root(a), root(b));
    }

    private String root(String node) {
        String at = node;
        for (String next = sameAs.get(at); next != null && !next.equals(at); next = sameAs.get(at)) {
            at = next;
        }
        return at;
    }

    // ---- helpers -----------------------------------------------------------------------------------------------------------

    private List<Generation> of(UUID content) {
        return generations.getOrDefault(content, List.of());
    }

    private static String original(UUID content, int generation) {
        return ManagedVolume.originalPath(content, generation).value();
    }

    private static String quarantine(UUID operation, String suffix) {
        String any = ManagedVolume.quarantinePath(operation, "x").value();
        return any.substring(0, any.length() - 1) + suffix;
    }

    private static Optional<Original> parse(String path) {
        Matcher m = ORIGINAL.matcher(path);
        if (!m.matches()) {
            return Optional.empty();
        }
        Original o = new Original(UUID.fromString(m.group(1)), m.group(2) == null ? 1 : Integer.parseInt(m.group(2)));
        return path.equals(original(o.content, o.generation)) ? Optional.of(o) : Optional.empty();
    }

    /** Names that some supported filesystem takes for one another. A value that is no portable path stands for itself. */
    private static String key(String path) {
        try {
            return PortableRelativePath.of(path).caseFoldKey();
        } catch (InvalidPortablePathException e) {
            return path;
        }
    }

    private void require(boolean holds, String subject, String otherwise) {
        if (!holds) {
            findings.add(new Finding(Kind.UNPROVED, subject, otherwise));
        }
    }

    private void active(String subject, String detail) {
        findings.add(new Finding(Kind.UNSAFE_ACTIVE, subject, detail));
    }

    private void ambiguous(String subject, String detail) {
        findings.add(new Finding(Kind.UNSAFE_AMBIGUOUS, subject, detail));
    }
}
