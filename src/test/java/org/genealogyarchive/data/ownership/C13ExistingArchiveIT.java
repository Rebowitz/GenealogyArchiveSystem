package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.data.ownership.HistoricalAdmission.Kind;
import org.genealogyarchive.data.ownership.Maintenance.Bootstrap;
import org.genealogyarchive.data.ownership.Maintenance.Maintain;
import org.genealogyarchive.data.ownership.Maintenance.Rebind;
import org.genealogyarchive.data.ownership.Maintenance.Transition;
import org.genealogyarchive.files.VolumeMarker;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.migration.SchemaMigrator;
import org.genealogyarchive.migration.SchemaStatus;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;
import org.genealogyarchive.testsupport.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C13: an archive that the accepted product created and filled under one database role is transferred to the
 * two adopted roles, taken through the one-time transition, used by the runtime role, and rebound. Everything is disposable.
 */
class C13ExistingArchiveIT {

    @TempDir
    Path temp;
    private PreservationFixture fx;
    private C13Harness h;
    private ArchivalFile kept;
    private UUID unfinished;
    private UUID recovered;
    private UUID cancelled;
    private UUID archive;

    @BeforeEach
    void setUp() throws IOException {
        fx = PreservationFixture.in(TestDatabase.createOwnedByOneRole(), temp);
        kept = fx.ingest(fx.editor, "a.tif", bytes("one"));
        fx.ingest(fx.editor, "same.tif", bytes("one"));
        damagedAndRepaired();
        ArchivalFile destroyed = fx.ingest(fx.editor, "d.tif", bytes("to be destroyed"));
        ArchivalFile deleted = fx.preservation().files().delete(fx.admin, destroyed.fileId(), destroyed.version(), "test");
        fx.process(fx.preservation().files().destroy(fx.admin, destroyed.fileId(), deleted.version(), "test", null).operationId());
        // The partial copy of the first is quarantined by recovery; the second still claims its own.
        recovered = interrupted("first.tif", new byte[3_000_000]);
        fx.preservation().recovery().runOnce();
        fx.process(recovered);
        assertThat(fx.operation(recovered).state()).isEqualTo(OperationState.COMPLETED);
        // Its copy is not the one it wrote, so it blocks, leaves that where it is as an unresolved object (W1), and is cancelled.
        cancelled = interrupted("cancelled.tif", new byte[3_000_002]);
        Files.write(fx.volumeRoot.resolve(fx.operation(cancelled).targetPath()), bytes("something else"));
        fx.preservation().recovery().runOnce();
        fx.process(cancelled);
        assertThat(fx.operation(cancelled).state()).isEqualTo(OperationState.BLOCKED);
        fx.preservation().operations().cancel(fx.admin, cancelled);
        fx.preservation().operations().performCancel(cancelled, "test");
        assertThat(fx.operation(cancelled).state()).isEqualTo(OperationState.CANCELLED);
        unfinished = interrupted("large.tif", new byte[3_000_001]);
        archive = JdbcClient.create(fx.ds).sql("SELECT archive_id FROM gas.archive_instance").query(UUID.class).single();
    }

    @AfterEach
    void tearDown() {
        fx.close();
    }

    private UUID interrupted(String name, byte[] content) {
        UUID id = fx.receive(fx.editor, name, content).operationId();
        fx.faults.crashAt(Point.DURING_COPY);
        assertThatThrownBy(() -> fx.process(id)).isInstanceOf(SimulatedCrash.class);
        return id;
    }

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private void damagedAndRepaired() throws IOException {
        ArchivalFile f = fx.ingest(fx.editor, "r.tif", bytes("to be repaired"));
        for (int i = 0; i < 2; i++) {
            Path stored = fx.storedPath(f);
            assertThat(stored.toFile().setWritable(true)).isTrue();
            Files.write(stored, bytes("damaged"));
            fx.scan(fx.services(), "FULL");
            FileOperation r = fx.preservation().repair().receive(fx.admin, f.contentId(), "good.tif", bytes("to be repaired").length,
                    new ByteArrayInputStream(bytes("to be repaired")));
            fx.process(r.operationId());
            assertThat(fx.operation(r.operationId()).state()).isEqualTo(OperationState.COMPLETED);
        }
    }

    private void transfer() throws Exception {
        fx.closeConnections();
        fx.db.awaitNoSession();
        h = C13Harness.existing(fx.db);
        h.host.markers = Map.of(fx.volumeId, VolumeMarker.readFrom(fx.volumeRoot).archiveId());
    }

    private Map<String, String> contents() {
        Map<String, String> all = new LinkedHashMap<>();
        for (String t : h.sql.sql("SELECT relname FROM pg_class WHERE relnamespace = 'gas'::regnamespace AND relkind = 'r' AND relname NOT IN"
                + " ('installation_state', 'maintenance_receipt') ORDER BY 1").query(String.class).list()) {
            all.put(t, h.sql.sql(("SELECT coalesce(md5(string_agg(r, '|' ORDER BY r)), '') FROM (SELECT (to_jsonb(t) - 'effect_owner_instance' - 'effect_owner_host'"
                    + " - 'effect_owner_pid' - 'effect_owner_started_at' - 'effect_owner_process_id' - 'effect_interval_id')::text AS r FROM gas.%s t %s) x")
                    .formatted(t, t.equals("flyway_schema_history") ? "WHERE version <> '0028'" : "")).query(String.class).single());
        }
        return all;
    }

    @Test
    void c13_30_anExistingArchiveKeepsItsRecordsAndIsUsedByTheRuntimeRole() throws Exception {
        transfer();
        Map<String, String> before = contents();
        assertThat(h.sql.sql("SELECT rolcanlogin OR rolcreaterole FROM pg_roles WHERE rolname = :r").param("r", fx.db.user()).query(Boolean.class).single()).isFalse();
        assertThat(h.sql.sql("SELECT count(*) FROM pg_shdepend WHERE refclassid = 'pg_authid'::regclass AND refobjid = CAST(:r AS regrole)")
                .param("r", fx.db.user()).query(Long.class).single()).as("the former role owns and may do nothing").isZero();
        assertThatThrownBy(() -> fx.db.connect().close()).isInstanceOf(SQLException.class);

        for (var wrong : List.of(new Transition(UUID.randomUUID()), new Bootstrap("another"), new Maintain())) {
            assertThatThrownBy(() -> h.run(wrong)).isInstanceOf(MaintenanceRefused.class);
        }
        Map<UUID, UUID> markers = h.host.markers;
        for (Map<UUID, UUID> bad : List.of(Map.<UUID, UUID>of(), Map.of(fx.volumeId, UUID.randomUUID()))) {
            h.host.markers = bad;
            assertThatThrownBy(() -> h.run(new Transition(archive))).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("marker");
        }
        assertThat(h.host.expectedArchiveId).as("compared before it is configured").isNull();
        assertThat(h.controlled()).isFalse();
        h.host.markers = markers;

        assertThat(h.run(new Transition(archive)).archiveId()).isEqualTo(archive);
        assertThat(h.receipts()).containsExactly("SEED", "READY");
        assertThat(h.sql.sql("SELECT archive_state || start_version || archive_id FROM gas.maintenance_receipt WHERE kind = 'SEED'").query(String.class).single())
                .isEqualTo("LEGACY_INITIALIZED0026" + archive);
        assertThat(contents()).isEqualTo(before);

        try (HikariDataSource runtime = DataSources.create(h.roles.runtime(), "runtime", 4)) {
            // The product as it is refuses the schema, and its command could not migrate with this account anyway (s.7.7 b).
            assertThat(new SchemaMigrator(runtime).status().state()).isEqualTo(SchemaStatus.State.AHEAD);
            assertThatThrownBy(() -> new SchemaMigrator(runtime).migrate()).isInstanceOf(SchemaMigrator.MigrationRefusedException.class);
            CoreServices services = CoreServices.create(runtime, new VolumeRoots(Map.of(fx.volumeId, fx.volumeRoot)), Clock.systemUTC(),
                    new PasswordHasher(4), fx.settings(), fx.faults);
            services.preservation().recovery().runOnce();
            services.preservation().processor().process(unfinished, () -> { });
            assertThat(services.preservation().context().operations().find(unfinished).orElseThrow().state()).isEqualTo(OperationState.COMPLETED);
            assertThat(services.preservation().context().files().find(kept.fileId())).isPresent();
        }
        h.run(new Maintain());
    }

    /** The accepted Phase 4 schema: every state the accepted writers left above is explained, and each kind of damage is not. */
    @Test
    void c13_31_eachUnexplainedRecordKeepsTheWholeArchiveOffline() throws Exception {
        transfer();
        h.run(new Transition(archive));
        record Damage(Kind kind, String change) {
        }
        String other = "00000000-0000-4000-8000-00000000000a";
        List<Damage> all = List.of(
                new Damage(Kind.UNPROVED, "UPDATE gas.file_content_generation SET storage_path = 'originals/00/00/x'"
                        + " WHERE storage_path = (SELECT min(storage_path) FROM gas.file_content_generation WHERE state = 'CURRENT')"),
                new Damage(Kind.UNPROVED, "DELETE FROM gas.physical_location_owner WHERE owner_kind = 'GENERATION'"),
                new Damage(Kind.UNPROVED, "DELETE FROM gas.physical_location_owner WHERE owner_kind = 'OPERATION'"),
                new Damage(Kind.UNPROVED, "UPDATE gas.physical_location_owner SET path = path || 'x'"),
                new Damage(Kind.UNPROVED, "UPDATE gas.file_operation SET outcome = 'SHARED_CONTENT' WHERE outcome = 'NEW_CONTENT'"),
                new Damage(Kind.UNPROVED, "UPDATE gas.file_operation SET target_path = target_path || 'x' WHERE target_path IS NOT NULL"),
                new Damage(Kind.UNPROVED, "UPDATE gas.file_operation SET quarantine_path = 'quarantine/x' WHERE kind = 'INGEST'"),
                new Damage(Kind.UNPROVED, "UPDATE gas.quarantine_object SET quarantine_path = 'quarantine/other'"),
                new Damage(Kind.UNPROVED, "UPDATE gas.quarantine_object SET reason = 'ATTESTED_OBJECT'"),
                // GAS-P4-004: two unfinished operations that plan the same generation.
                new Damage(Kind.UNSAFE_ACTIVE, """
                        INSERT INTO gas.file_operation SELECT (jsonb_populate_record(NULL::gas.file_operation,
                            to_jsonb(o) || '{"operation_id": "%s", "batch_id": null, "item_key": null}')).*
                          FROM gas.file_operation o WHERE o.operation_id = '%s'""".formatted(other, unfinished)),
                new Damage(Kind.UNSAFE_ACTIVE, """
                        INSERT INTO gas.unresolved_object (unresolved_id, volume_id, path, operation_id, content_id, kind, detail)
                        SELECT '%s', o.volume_id, o.target_path, d.operation_id, d.content_id, 'CURRENT_COPY', 'x'
                          FROM gas.file_operation o, gas.file_operation d WHERE o.operation_id = '%s' AND d.kind = 'DESTROY'""".formatted(other, unfinished)),
                new Damage(Kind.UNSAFE_AMBIGUOUS, "UPDATE gas.quarantine_object SET content_id = (SELECT content_id FROM gas.file_operation WHERE operation_id = '"
                        + unfinished + "')"));
        try (Connection c = h.db.connectAsDba(); var s = c.createStatement()) {
            JdbcClient jdbc = JdbcClient.create(new org.springframework.jdbc.datasource.SingleConnectionDataSource(c, true));
            assertThat(HistoricalAdmission.examine(jdbc).findings()).isEmpty();
            c.setAutoCommit(false);
            // The constraints keep most of this out; a restore, an older build or a hand can still have left it.
            s.execute("SET LOCAL session_replication_role = 'replica'");
            for (Damage d : all) {
                s.execute("SAVEPOINT d");
                for (String check : List.of("file_operation", "file_content_generation", "quarantine_object", "physical_location_owner", "unresolved_object")) {
                    s.execute("DO $$ DECLARE k record; BEGIN FOR k IN SELECT conname FROM pg_constraint WHERE conrelid = 'gas." + check
                            + "'::regclass AND contype = 'c' LOOP EXECUTE format('ALTER TABLE gas." + check + " DROP CONSTRAINT %I', k.conname); END LOOP; END $$");
                }
                assertThat(s.executeUpdate(d.change)).as(d.change).isPositive();
                assertThat(HistoricalAdmission.examine(jdbc).findings()).as(d.change).extracting(HistoricalAdmission.Finding::kind).contains(d.kind);
                s.execute("ROLLBACK TO d");
            }
            assertThat(HistoricalAdmission.examine(jdbc).findings()).isEmpty();
            c.rollback();
        }
        // One of them through the whole maintenance: not reopened, and admitted once the record is right again.
        h.sql.sql("DELETE FROM gas.physical_location_owner WHERE owner_kind = 'GENERATION' AND content_id = :c").param("c", kept.contentId()).update();
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("Historical admission: UNPROVED");
        assertThat(h.mode()).isEqualTo("OFFLINE");
        assertThat(h.runtimeOpen()).isFalse();
        h.sql.sql("INSERT INTO gas.physical_location_owner (volume_id, path, owner_kind, content_id, generation) SELECT volume_id, storage_path, 'GENERATION',"
                + " content_id, generation FROM gas.file_content_generation WHERE content_id = :c").param("c", kept.contentId()).update();
        h.run(new Maintain());
    }

    private static final String CLAIMED = "00000000-0000-4000-8000-000000000095";

    /** An OPERATION_COPY record of {@code operation} at {@code path}, both SQL expressions over {@code o}. */
    private static String ownCopy(String operation, String path, boolean named, boolean open) {
        return "INSERT INTO gas.unresolved_object (unresolved_id, volume_id, path, operation_id, content_id, kind, detail"
                + (open ? "" : ", status, resolution, resolution_detail, resolved_at") + ") SELECT '" + CLAIMED + "', o.volume_id, " + path
                + ", o.operation_id, " + (named ? "o.content_id" : "NULL") + ", 'OPERATION_COPY', 'x'"
                + (open ? "" : ", 'RESOLVED', 'ABSENT', 'x', now()") + " FROM gas.file_operation o WHERE o.operation_id = " + operation;
    }

    /** Finding 94-03: W1 needs a record that the location was the operation's target. */
    @Test
    void a95_03_anOwnCopyIsAdmittedOnlyAtAWitnessedTargetOfItsOperation() throws Exception {
        transfer();
        h.run(new Transition(archive));
        assertThat(h.sql.sql("SELECT kind || ' ' || status || ' ' || (path = (SELECT target_path FROM gas.file_operation o WHERE o.operation_id = u.operation_id))"
                        + " FROM gas.unresolved_object u WHERE operation_id = :o").param("o", cancelled).query(String.class).single())
                .as("a real one, written by the product and admitted").isEqualTo("OPERATION_COPY OPEN true");
        assertThat(h.sql.sql("SELECT count(*) FROM gas.file_operation WHERE kind = 'REPAIR' AND outcome = 'REPAIRED'").query(Long.class).single())
                .as("repeated repairs, admitted").isEqualTo(2);

        String repair = "(SELECT operation_id FROM gas.file_operation WHERE kind = 'REPAIR' ORDER BY target_generation DESC LIMIT 1)";
        String elsewhere = "regexp_replace(o.target_path, '[.]g[0-9]+$', '') || '.g99'";
        String unknown = "replace(regexp_replace(o.target_path, '[.]g[0-9]+$', ''), o.content_id::text, '" + CLAIMED + "')";
        String former = "(SELECT source_path FROM gas.quarantine_object q WHERE q.operation_id = o.operation_id AND q.reason = 'PARTIAL_COPY')";
        try (Connection c = h.db.connectAsDba(); var s = c.createStatement()) {
            JdbcClient jdbc = JdbcClient.create(new org.springframework.jdbc.datasource.SingleConnectionDataSource(c, true));
            c.setAutoCommit(false);
            for (boolean open : List.of(true, false)) {
                for (String unwitnessed : List.of(ownCopy(repair, elsewhere, true, open),
                        ownCopy("'" + recovered + "'", elsewhere, true, open), ownCopy("'" + recovered + "'", elsewhere, false, open),
                        ownCopy("'" + unfinished + "'", unknown, false, open))) {
                    assertThat(s.executeUpdate(unwitnessed)).isEqualTo(1);
                    assertThat(HistoricalAdmission.examine(jdbc).findings()).as(unwitnessed).anySatisfy(f -> {
                        assertThat(f.kind()).isEqualTo(Kind.UNPROVED);
                        assertThat(f.subject()).contains(CLAIMED);
                    });
                    c.rollback();
                }
                // The quarantine entry of its partial copy records where its target was before; nothing else would.
                assertThat(s.executeUpdate(ownCopy("'" + recovered + "'", former, true, open))).isEqualTo(1);
                assertThat(HistoricalAdmission.examine(jdbc).findings()).as("a former target with its record").isEmpty();
                s.execute("SET LOCAL session_replication_role = 'replica'");
                s.executeUpdate("DELETE FROM gas.quarantine_object WHERE operation_id = '" + recovered + "'");
                assertThat(HistoricalAdmission.examine(jdbc).findings()).as("without it").anySatisfy(f -> {
                    assertThat(f.kind()).isEqualTo(Kind.UNPROVED);
                    assertThat(f.subject()).contains(CLAIMED);
                });
                c.rollback();
            }
        }
        // Through the whole maintenance, open and settled: no READY, no reopening, and nothing rewritten to make it fit.
        for (boolean open : List.of(true, false)) {
            h.sql.sql(ownCopy(repair, elsewhere, true, open)).update();
            assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class)
                    .hasMessageContaining("Historical admission: UNPROVED unresolved object " + CLAIMED);
            assertThat(h.mode()).isEqualTo("OFFLINE");
            assertThat(h.runtimeOpen()).isFalse();
            assertThat(h.host.calls).last().isEqualTo("keepReport");
            h.host.calls.clear();
            assertThatThrownBy(() -> h.reopen()).isInstanceOf(MaintenanceRefused.class);
            assertThat(h.host.calls).isEmpty();
            try (Connection c = h.db.connectAsDba(); var s = c.createStatement()) {
                s.execute("SET session_replication_role = 'replica'");
                assertThat(s.executeUpdate("DELETE FROM gas.unresolved_object WHERE unresolved_id = '" + CLAIMED + "'")).isEqualTo(1);
            }
        }
        h.run(new Maintain());
        assertThat(h.mode()).isEqualTo("READY");
    }

    private void own(String host, String process) {
        h.sql.sql("""
                UPDATE gas.file_operation SET effect_owner_instance = gen_random_uuid(), effect_owner_host = :h, effect_owner_pid = 4242,
                       effect_owner_started_at = '2026-01-01T00:00:00Z', effect_owner_process_id = :p, effect_interval_id = gen_random_uuid()
                 WHERE operation_id = :o
                """).param("h", host).param("p", process).param("o", unfinished).update();
    }

    private String owner() {
        return h.sql.sql("SELECT coalesce(effect_owner_host, 'none') FROM gas.file_operation WHERE operation_id = :o").param("o", unfinished).query(String.class).single();
    }

    /** s.5.4, s.7.6: only an owner whose exclusion this attempt records is released, and never one that cannot be read. */
    @Test
    void c13_32_aFormerHostsOwnershipIsReleasedOnlyByTheRebindingThatExcludesIt() throws Exception {
        String process = "gas-pid/1;windows;pid=4242;created=134112345678901234";
        transfer();
        h.run(new Transition(archive));
        String formerHost = h.host.hostId;

        own(formerHost, process);
        h.run(new Maintain());
        assertThat(owner()).as("the runtime decides about its own host's processes").isEqualTo(formerHost);
        h.host.storage = "local disk; the host was restarted";
        faultAtTheRelease(CommitFaults.Fault.REQUEST_LOST);
        h.run(new Maintain());
        assertThat(owner()).isEqualTo("none");
        assertThat(releases()).as("the lost COMMIT was repeated").isEqualTo(1);
        h.host.storage = null;

        own("a third host", process);
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("another host");
        own(formerHost, "not a process identity");
        assertThatThrownBy(() -> h.run(new Maintain())).isInstanceOf(MaintenanceRefused.class).hasMessageContaining("cannot be attributed");
        assertThat(h.mode()).isEqualTo("OFFLINE");

        own(formerHost, process);
        h.host.hostId = "synthetic-new-host";
        faultAtTheRelease(CommitFaults.Fault.ACKNOWLEDGMENT_LOST);
        h.run(new Rebind(h.host.installationId, formerHost, "former host is off", "restored together"));
        assertThat(owner()).isEqualTo("none");
        assertThat(releases()).as("the COMMIT without an answer was not repeated").isEqualTo(2);
        assertThat(h.sql.sql("SELECT detail FROM gas.file_operation_event WHERE operation_id = :o ORDER BY seq DESC LIMIT 1").param("o", unfinished)
                .query(String.class).single()).startsWith("EFFECT_OWNER_RELEASED_OFFLINE").contains("former host is off");
        assertThat(h.sql.sql("SELECT target_created FROM gas.file_operation WHERE operation_id = :o").param("o", unfinished).query(Boolean.class).single())
                .as("nothing else is decided for it").isTrue();
    }

    private final java.util.concurrent.atomic.AtomicBoolean faulted = new java.util.concurrent.atomic.AtomicBoolean();

    private void faultAtTheRelease(CommitFaults.Fault fault) {
        faulted.set(false);
        h.faults = c -> h.host.transition.startsWith("the release") && !faulted.getAndSet(true) ? fault : CommitFaults.Fault.NONE;
    }

    private long releases() {
        assertThat(faulted).as("the fault was injected").isTrue();
        return h.sql.sql("SELECT count(*) FROM gas.file_operation_event WHERE operation_id = :o AND detail LIKE 'EFFECT_OWNER_RELEASED_OFFLINE%'")
                .param("o", unfinished).query(Long.class).single();
    }

    /**
     * GAS-P4-047: a closed session may last a moment longer on the server. The script refuses while it is there, and the test waits for its end;
     * here it ends only after the wait has begun.
     */
    @Test
    void p047_theTransferWaitsForTheLastSessionAndTheScriptRefusesUntilThen() throws Exception {
        Connection last = fx.db.connect();
        fx.closeConnections();
        assertThatThrownBy(() -> fx.db.provisionExisting()).as("the script itself does not wait").hasMessageContaining("still has a session");
        CompletableFuture<Void> end = CompletableFuture.runAsync(() -> {
            try {
                last.close();
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }, CompletableFuture.delayedExecutor(1, TimeUnit.SECONDS));
        transfer();
        assertThat(end).as("it waited").isCompleted();
        h.run(new Transition(archive));
    }

    /** GAS-P4-047: what closing the test's own pool leaves behind once an upload has been renewed, and no waiting would end. */
    @Test
    void p047_theConnectionThatRenewsUploadsIsClosedForTheTransfer() throws Exception {
        fx.preservation().context().operations().renewReceiver(UUID.randomUUID(), java.time.Duration.ofSeconds(1));
        fx.ds.close();
        try (Connection dba = fx.db.connectAsDba(); var s = dba.prepareStatement("SELECT count(*) FILTER (WHERE application_name LIKE '%renewal'),"
                + " count(*) FILTER (WHERE application_name NOT LIKE '%renewal') FROM pg_stat_activity WHERE usename = ?")) {
            s.setString(1, fx.db.user());
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
            long renewing;
            long others;
            do {
                Thread.sleep(50);
                try (var rs = s.executeQuery()) {
                    rs.next();
                    renewing = rs.getLong(1);
                    others = rs.getLong(2);
                }
            } while (others > 0 && System.nanoTime() < deadline);
            assertThat(others).as("the pool that was closed").isZero();
            assertThat(renewing).as("the one that was not").isEqualTo(1);
        }
        assertThatThrownBy(() -> fx.db.provisionExisting()).hasMessageContaining("still has a session");
        transfer();
        h.run(new Transition(archive));
    }

    /** The transfer affects this installation only, and refuses, changing nothing, where it might affect more. */
    @Test
    void c13_33_theTransferRefusesARoleThatIsUsedForAnythingElse() throws Exception {
        String former = fx.db.user();
        String db = fx.db.name();
        try (Connection busy = fx.db.connect()) {
            assertThatThrownBy(() -> fx.db.provisionExisting()).hasMessageContaining("still has a session");
            assertThat(busy.isValid(5)).isTrue();
        }
        fx.closeConnections();
        try (TestDatabase other = TestDatabase.createFresh(); Connection dba = fx.db.connectAsDba(); var s = dba.createStatement();
             Connection there = DriverManager.getConnection(other.url(), other.user(), other.password()); var t = there.createStatement()) {
            fx.db.awaitNoSession();
            Map<String, String> obstacles = new LinkedHashMap<>();
            obstacles.put("ALTER ROLE " + former + " SUPERUSER", "ALTER ROLE " + former + " NOSUPERUSER");
            obstacles.put("CREATE TABLE public.x (a int); ALTER TABLE public.x OWNER TO " + former, "DROP TABLE public.x");
            obstacles.put("GRANT " + former + " TO pg_monitor", "REVOKE " + former + " FROM pg_monitor");
            obstacles.put("ALTER TABLE gas.worker_presence OWNER TO CURRENT_USER", "ALTER TABLE gas.worker_presence OWNER TO " + former);
            obstacles.put("GRANT CONNECT ON DATABASE " + other.name() + " TO " + former, "REVOKE CONNECT ON DATABASE " + other.name() + " FROM " + former);
            obstacles.put("CREATE ROLE " + db + "_admin", "DROP ROLE " + db + "_admin");
            for (var o : obstacles.entrySet()) {
                s.execute(o.getKey());
                assertThatThrownBy(() -> fx.db.provisionExisting()).as(o.getKey()).hasMessageContaining("Transfer refused");
                s.execute(o.getValue());
            }
            t.execute("CREATE TABLE public.y (a int); ALTER TABLE public.y OWNER TO " + former);
            assertThatThrownBy(() -> fx.db.provisionExisting()).hasMessageContaining(other.name());
            t.execute("DROP TABLE public.y");
            try (var rs = s.executeQuery("SELECT pg_get_userbyid(datdba), (SELECT rolcanlogin FROM pg_roles WHERE rolname = '" + former
                    + "') FROM pg_database WHERE datname = current_database()")) {
                rs.next();
                assertThat(rs.getString(1)).isEqualTo(former);
                assertThat(rs.getBoolean(2)).isTrue();
            }
        }
        transfer();
        h.run(new Transition(archive));
    }
}
