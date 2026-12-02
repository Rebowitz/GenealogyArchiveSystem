package gateb.maint;

import gateb.db.GatebFlyway;
import gateb.fence.InstallationFence;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.output.ValidateResult;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.archive.ArchiveInstance;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.data.Transactions;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * TEST-ONLY maintenance-tool prototype (D4-37 AU-3, AU-5; feasibility branch only; never merged). Architecture C
 * contract §6.4 entry M-1…M-6, §7.1 migration, §6.5 exit X-1…X-3, §7.5 bootstrap B-4, §7.6 rebind, §6.6 actual-state
 * reading and §7.4 unknown-COMMIT classification by kind. Receipts use the <b>OD-5 dedicated-table stand-in</b>
 * ({@code gas.gateb_maintenance_receipt}); results that depend on that representation must be reported as such.
 * <p>
 * Every database step runs on the administrative connection given to the tool (never the runtime role). Before each
 * administrative COMMIT the tool records its own backend {@code (pid, backend_start)}, the attempt, the kind and the
 * expected old and new values in its local log (§7.4 step 1). Nothing here is executed before AU-9.
 */
public final class MaintenanceTool implements AutoCloseable {

    /** Archive state classified at M-1 (§6.4, §7.5). */
    public enum ArchiveState { PRISTINE, INITIALIZED, LEGACY_INITIALIZED, MISMATCH }

    /** Unknown-COMMIT decision (§7.4). */
    public enum Decision { COMMITTED, NOT_COMMITTED, REFUSE, UNDECIDED_BACKEND_PRESENT }

    public record Backend(int pid, String backendStart) {
    }

    public record Config(UUID installationId, String hostId, UUID expectedArchiveId, String runtimeRole,
                         Path fenceObject, Path fenceAnchor, Path repositoryRoot, String operatorPrincipal,
                         List<String> services) {
    }

    /** A refusal: the tool stops and the state stays as found. */
    public static final class Refused extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public Refused(String step, String reason) {
            super(step + " refused: " + reason);
        }
    }

    private final Connection admin;
    private final DataSource adminDataSource;
    private final Config cfg;
    private final ServiceFreeze freeze;
    private final Consumer<String> localLog;
    private final Backend own;
    private InstallationFence.Exclusive fence;

    public MaintenanceTool(Connection admin, DataSource adminDataSource, Config cfg, ServiceFreeze freeze,
                           Consumer<String> localLog) throws SQLException {
        this.admin = admin;
        this.adminDataSource = adminDataSource;
        this.cfg = cfg;
        this.freeze = freeze;
        this.localLog = localLog;
        admin.setAutoCommit(true);
        this.own = backendOf(admin);
        localLog.accept("tool backend " + own);
    }

    public Backend ownBackend() {
        return own;
    }

    static Backend backendOf(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT pg_backend_pid(), backend_start::text FROM pg_stat_activity WHERE pid = pg_backend_pid()");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return new Backend(rs.getInt(1), rs.getString(2));
        }
    }

    // ---- M-1 --------------------------------------------------------------------------------------------------

    public ArchiveState m1Bind() throws SQLException {
        List<UUID> archives = uuids("SELECT archive_id FROM gas.archive_instance", true);
        ArchiveState state;
        if (archives.isEmpty()) {
            state = cfg.expectedArchiveId() == null ? ArchiveState.PRISTINE : ArchiveState.MISMATCH;
        } else if (archives.size() != 1) {
            state = ArchiveState.MISMATCH;
        } else if (cfg.expectedArchiveId() == null) {
            state = ArchiveState.LEGACY_INITIALIZED;
        } else {
            state = archives.get(0).equals(cfg.expectedArchiveId()) ? ArchiveState.INITIALIZED : ArchiveState.MISMATCH;
        }
        if (state == ArchiveState.MISMATCH) {
            throw new Refused("M-1", "archive mismatch (stored " + archives + ", configured " + cfg.expectedArchiveId() + ")");
        }
        Optional<String[]> binding = singleton();
        if (binding.isPresent() && (!binding.get()[1].equals(cfg.installationId().toString())
                || !binding.get()[2].equals(cfg.hostId()))) {
            throw new Refused("M-1", "installation_state binding " + binding.get()[1] + "/" + binding.get()[2]
                    + " is not this installation and host (rebind is a separate step, §7.6)");
        }
        localLog.accept("M-1 " + state + " database=" + databaseIdentity() + " binding=" + binding.map(b -> b[0] + "/" + b[3]).orElse("none"));
        return state;
    }

    // ---- M-2 .. M-5 -------------------------------------------------------------------------------------------

    public List<String> m2Freeze() throws IOException {
        List<String> states = freeze.freeze(cfg.services());
        localLog.accept("M-2 freeze " + states);
        return states;
    }

    public void m3CloseAdmission() throws SQLException {
        exec("ALTER ROLE " + quoteIdent(cfg.runtimeRole()) + " NOLOGIN");
        localLog.accept("M-3 runtime role NOLOGIN");
    }

    public void m4ExcludeProducers() {
        InstallationFence.Outcome o = InstallationFence.tryExclusive(cfg.fenceObject(), cfg.fenceAnchor());
        if (o instanceof InstallationFence.Exclusive ex) {
            fence = ex;
            localLog.accept("M-4 exclusive fence held");
            return;
        }
        throw new Refused("M-4", ((InstallationFence.Refused) o).reason());
    }

    /**
     * M-5: every backend of this database other than the tool's own known connections is terminated by PID after
     * re-validating its {@code (pid, backend_start)}, and its absence is confirmed on a fresh snapshot. A prepared
     * transaction, an unexpected privileged backend or a remaining backend refuses.
     */
    public List<Backend> m5Drain(List<Backend> toolConnections, long confirmMillis) throws SQLException {
        if (!uuids("SELECT NULL::uuid FROM pg_prepared_xacts WHERE database = current_database()", true).isEmpty()) {
            throw new Refused("M-5", "prepared transaction present (never resolved automatically)");
        }
        List<Backend> others = new ArrayList<>();
        List<String> privileged = new ArrayList<>();
        try (PreparedStatement ps = admin.prepareStatement("""
                SELECT a.pid, a.backend_start::text, coalesce(r.rolsuper, false), a.usename
                  FROM pg_stat_activity a LEFT JOIN pg_roles r ON r.rolname = a.usename
                 WHERE a.datname = current_database() AND a.backend_type = 'client backend'
                """); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Backend b = new Backend(rs.getInt(1), rs.getString(2));
                if (b.equals(own) || toolConnections.contains(b)) {
                    continue;
                }
                if (rs.getBoolean(3)) {
                    privileged.add(rs.getString(4) + " " + b);
                }
                others.add(b);
            }
        }
        if (!privileged.isEmpty()) {
            throw new Refused("M-5", "unexpected privileged backend(s): " + privileged);
        }
        localLog.accept("M-5 backends before drain " + others);
        for (Backend b : others) {
            try (PreparedStatement ps = admin.prepareStatement("""
                    SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE pid = ? AND backend_start::text = ?
                    """)) {
                ps.setInt(1, b.pid());
                ps.setString(2, b.backendStart());
                ps.executeQuery().close();
            }
        }
        long deadline = System.nanoTime() + confirmMillis * 1_000_000L;
        List<Backend> remaining = new ArrayList<>(others);
        while (!remaining.isEmpty()) {
            remaining.removeIf(b -> !present(b));
            if (remaining.isEmpty() || System.nanoTime() - deadline >= 0) {
                break;
            }
            sleep(100);
        }
        if (!remaining.isEmpty()) {
            throw new Refused("M-5", "backend(s) still present after termination: " + remaining);
        }
        localLog.accept("M-5 drained " + others.size() + " backend(s); none remain");
        return others;
    }

    // ---- M-6, X-2, rebind: CAS + exact receipt in one transaction (§9.2) ---------------------------------------

    /** M-6 for an existing {@code installation_state}: READY -> OFFLINE with a new attempt and an ENTER_OFFLINE receipt. */
    public UUID m6Offline() throws SQLException {
        String[] s = singleton().orElseThrow(() -> new Refused("M-6", "no installation_state (the control migration creates it)"));
        UUID previous = UUID.fromString(s[3]);
        if ("OFFLINE".equals(s[0])) {
            localLog.accept("M-6 already OFFLINE in attempt " + previous + "; reused (§6.6)");
            return previous;
        }
        UUID attempt = UUID.randomUUID();
        UUID receipt = UUID.randomUUID();
        localLog.accept("M-6 BEFORE COMMIT backend=" + own + " receipt=" + receipt + " kind=ENTER_OFFLINE old=READY/" + previous
                + " new=OFFLINE/" + attempt);
        transaction(() -> {
            int n = update("""
                    UPDATE gas.installation_state SET mode = 'OFFLINE', maintenance_attempt_id = ?::uuid, changed_at = clock_timestamp()
                     WHERE mode = 'READY' AND maintenance_attempt_id = ?::uuid AND installation_id = ?::uuid AND host_id = ?
                    """, attempt.toString(), previous.toString(), cfg.installationId().toString(), cfg.hostId());
            if (n != 1) {
                throw new Refused("M-6", "CAS matched " + n + " rows");
            }
            insertReceipt(receipt, attempt, "ENTER_OFFLINE", "old_mode, new_mode, old_attempt_id", "'READY', 'OFFLINE', ?::uuid",
                    previous.toString());
        });
        return attempt;
    }

    /** X-2: OFFLINE -> READY on the current attempt with the report digest, and a READY receipt. */
    public void x2Ready(UUID attempt, byte[] reportDigest) throws SQLException {
        UUID receipt = UUID.randomUUID();
        localLog.accept("X-2 BEFORE COMMIT backend=" + own + " receipt=" + receipt + " kind=READY old=OFFLINE/" + attempt
                + " digest=" + HexFormat.of().formatHex(reportDigest));
        transaction(() -> {
            int n = update("""
                    UPDATE gas.installation_state SET mode = 'READY', ready_report_digest = ?, changed_at = clock_timestamp()
                     WHERE mode = 'OFFLINE' AND maintenance_attempt_id = ?::uuid AND installation_id = ?::uuid AND host_id = ?
                    """, reportDigest, attempt.toString(), cfg.installationId().toString(), cfg.hostId());
            if (n != 1) {
                throw new Refused("X-2", "CAS matched " + n + " rows");
            }
            insertReceipt(receipt, attempt, "READY", "old_mode, new_mode, ready_report_digest", "'OFFLINE', 'READY', ?", reportDigest);
        });
    }

    /** §7.6 rebind: one transaction, CAS of the binding pair and a REBIND receipt. */
    public void rebind(UUID attempt, UUID oldInstallation, String oldHost, UUID newInstallation, String newHost,
                       String statements) throws SQLException {
        UUID receipt = UUID.randomUUID();
        localLog.accept("REBIND BEFORE COMMIT backend=" + own + " receipt=" + receipt + " old=" + oldInstallation + "/" + oldHost
                + " new=" + newInstallation + "/" + newHost);
        transaction(() -> {
            int n = update("""
                    UPDATE gas.installation_state SET installation_id = ?::uuid, host_id = ?, changed_at = clock_timestamp()
                     WHERE mode = 'OFFLINE' AND maintenance_attempt_id = ?::uuid AND installation_id = ?::uuid AND host_id = ?
                    """, newInstallation.toString(), newHost, attempt.toString(), oldInstallation.toString(), oldHost);
            if (n != 1) {
                throw new Refused("REBIND", "CAS matched " + n + " rows");
            }
            insertReceipt(receipt, attempt, "REBIND",
                    "old_installation_id, new_installation_id, old_host_id, new_host_id, recorded_statements_override",
                    "?::uuid, ?::uuid, ?, ?, ?", oldInstallation.toString(), newInstallation.toString(), oldHost, newHost, statements);
        });
    }

    // ---- Migration (§7.1) -----------------------------------------------------------------------------------

    /** E-1/E-2 then migrate to {@code target} (null: all). Native Flyway history is the evidence (E-5). */
    public String migrate(GatebFlyway.Seed seed, String target) {
        ValidateResult v = GatebFlyway.validatePrefix(adminDataSource, cfg.repositoryRoot(), seed);
        if (!v.validationSuccessful) {
            throw new Refused("migrate", "history is not a validated prefix of the target chain: " + v.getAllErrorMessages());
        }
        var r = GatebFlyway.migrate(adminDataSource, cfg.repositoryRoot(), seed, target);
        localLog.accept("migrate executed=" + r.migrationsExecuted + " target=" + r.targetSchemaVersion);
        return r.targetSchemaVersion;
    }

    /** MIGRATED aggregate checkpoint, its own transaction, written after the migrations it summarises (§7.1 E-5). */
    public void migratedReceipt(UUID attempt, String startVersion, boolean reconciled) throws SQLException {
        String finalVersion = currentVersion();
        UUID receipt = UUID.randomUUID();
        transaction(() -> insertReceipt(receipt, attempt, "MIGRATED", "reconciled, start_version, final_version", "?, ?, ?",
                reconciled, startVersion == null ? "none" : startVersion, finalVersion == null ? "none" : finalVersion));
        localLog.accept("MIGRATED receipt " + receipt + " " + startVersion + " -> " + finalVersion + " reconciled=" + reconciled);
    }

    public String currentVersion() {
        MigrationInfo c = GatebFlyway.configure(adminDataSource, cfg.repositoryRoot(),
                new GatebFlyway.Seed(cfg.installationId(), cfg.hostId(), UUID.randomUUID(), UUID.randomUUID(), "-"), null)
                .info().current();
        return c == null || c.getVersion() == null ? null : c.getVersion().getVersion();
    }

    // ---- B-4 bootstrap (§7.5) ---------------------------------------------------------------------------------

    /**
     * B-4: the accepted {@code ArchiveService.initialize} transaction (table lock, refuse if a row exists, mint, insert,
     * change history) joined by the ARCHIVE_INITIALIZED receipt, in one administrative transaction. Allowed only when
     * the row is OFFLINE in this attempt, its SEED receipt records PRISTINE, no archive row exists and no expected ID
     * is configured.
     */
    public UUID bootstrapInitialize(UUID attempt, CoreServices core, String archiveName) {
        if (cfg.expectedArchiveId() != null) {
            throw new Refused("B-4", "an expected Archive ID is configured");
        }
        UUID receipt = UUID.randomUUID();
        localLog.accept("B-4 BEFORE COMMIT receipt=" + receipt + " attempt=" + attempt);
        // {@code core} must be assembled on adminDataSource, so that initialize() joins this transaction.
        var tx = Transactions.template(adminDataSource);
        return tx.execute(status -> {
            var jdbc = org.springframework.jdbc.core.simple.JdbcClient.create(adminDataSource);
            boolean allowed = Boolean.TRUE.equals(jdbc.sql("""
                    SELECT EXISTS (SELECT 1 FROM gas.installation_state s WHERE s.mode = 'OFFLINE' AND s.maintenance_attempt_id = :a)
                       AND EXISTS (SELECT 1 FROM gas.gateb_maintenance_receipt r WHERE r.attempt_id = :a AND r.kind = 'SEED'
                                   AND r.archive_state = 'PRISTINE')
                       AND NOT EXISTS (SELECT 1 FROM gas.archive_instance)
                    """).param("a", attempt).query(Boolean.class).single());
            if (!allowed) {
                throw new Refused("B-4", "not OFFLINE in this attempt with a PRISTINE SEED and no archive row");
            }
            ArchiveInstance created = core.archives().initialize(Actor.commandLine(), archiveName); // joins this transaction
            jdbc.sql("""
                    INSERT INTO gas.gateb_maintenance_receipt (receipt_id, attempt_id, kind, archive_id, new_installation_id,
                        new_host_id, database_identity, operator_principal, recorded_statements)
                    VALUES (:r, :a, 'ARCHIVE_INITIALIZED', :id, :inst, :host,
                            current_database() || '@' || (SELECT system_identifier::text FROM pg_control_system()), :op, :st)
                    """).param("r", receipt).param("a", attempt).param("id", created.archiveId())
                    .param("inst", cfg.installationId()).param("host", cfg.hostId()).param("op", cfg.operatorPrincipal())
                    .param("st", "bootstrap initialization").update();
            return created.archiveId();
        });
    }

    // ---- X-1, X-3 -----------------------------------------------------------------------------------------------

    /** X-1: read-only validation; the report is written to {@code reportFile}; its SHA-256 is returned. */
    public byte[] x1Validate(Path reportFile, GatebFlyway.Seed seed) throws Exception {
        List<String> lines = new ArrayList<>();
        ValidateResult v = GatebFlyway.validate(adminDataSource, cfg.repositoryRoot(), seed);
        lines.add("schema validation: " + (v.validationSuccessful ? "OK" : v.getAllErrorMessages()));
        lines.add("schema version: " + currentVersion());
        List<UUID> archives = uuids("SELECT archive_id FROM gas.archive_instance", true);
        lines.add("archive: " + archives + " expected: " + cfg.expectedArchiveId());
        lines.add("binding: " + singleton().map(s -> String.join("/", s)).orElse("none"));
        lines.add("runtime role: " + roleFacts(cfg.runtimeRole()));
        lines.add("historical admission (§8): NOT EVALUATED by the Gate B prototype");
        boolean ok = v.validationSuccessful && archives.size() == 1 && archives.get(0).equals(cfg.expectedArchiveId());
        lines.add("result: " + (ok ? "VALID" : "INVALID"));
        String report = String.join("\n", lines) + "\n";
        Files.writeString(reportFile, report, StandardCharsets.UTF_8);
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(report.getBytes(StandardCharsets.UTF_8));
        localLog.accept("X-1 " + (ok ? "VALID" : "INVALID") + " digest=" + HexFormat.of().formatHex(digest));
        if (!ok) {
            throw new Refused("X-1", "validation failed; see " + reportFile);
        }
        return digest;
    }

    /** X-3 (c) and (d); (a) and (b) are external file actions of the run. Each idempotent. */
    public List<String> x3Reopen() throws SQLException, IOException {
        exec("ALTER ROLE " + quoteIdent(cfg.runtimeRole()) + " LOGIN");
        List<String> states = freeze.unfreeze(cfg.services());
        localLog.accept("X-3 runtime LOGIN; services " + states);
        return states;
    }

    // ---- §6.6 and §7.4 ------------------------------------------------------------------------------------------

    /** §6.6: the actual state, read without assuming any step completed. */
    public String actualState() throws SQLException, IOException {
        return "installation_state=" + singleton().map(s -> String.join("/", s)).orElse("none")
                + " schema=" + currentVersion() + " runtimeRole=" + roleFacts(cfg.runtimeRole())
                + " services=" + freeze.states(cfg.services())
                + " freezeSnapshotPendingRestoration=" + freeze.recorded().isPresent();
    }

    /**
     * §7.4 for ENTER_OFFLINE, REBIND and READY: decide only after the attempting backend is confirmed gone, from the
     * exact receipt plus the singleton.
     */
    public Decision classifyStateTransition(Backend attempting, UUID receiptId, String kind, UUID attempt,
                                            String expectedOldMode, String expectedNewMode, long confirmMillis) throws SQLException {
        if (!confirmAbsent(attempting, confirmMillis)) {
            return Decision.UNDECIDED_BACKEND_PRESENT;
        }
        Optional<String[]> s = singleton();
        boolean receipt = exists("SELECT 1 FROM gas.gateb_maintenance_receipt WHERE receipt_id = ?::uuid AND kind = ? AND attempt_id = ?::uuid",
                receiptId.toString(), kind, attempt.toString());
        boolean otherReceipt = exists("SELECT 1 FROM gas.gateb_maintenance_receipt WHERE kind = ? AND attempt_id = ?::uuid AND receipt_id <> ?::uuid",
                kind, attempt.toString(), receiptId.toString());
        if (s.isEmpty() || otherReceipt) {
            return Decision.REFUSE;
        }
        if (receipt && s.get()[0].equals(expectedNewMode)) {
            return Decision.COMMITTED;
        }
        if (!receipt && s.get()[0].equals(expectedOldMode)) {
            return Decision.NOT_COMMITTED;
        }
        return Decision.REFUSE;
    }

    /** §7.4 SEED: history row, installation_state and SEED receipt all present, or none. */
    public Decision classifySeed(Backend attempting, UUID attempt, String controlVersion, long confirmMillis) throws SQLException {
        if (!confirmAbsent(attempting, confirmMillis)) {
            return Decision.UNDECIDED_BACKEND_PRESENT;
        }
        boolean history = exists("SELECT 1 FROM gas.flyway_schema_history WHERE version = ? AND success", controlVersion);
        boolean table = exists("SELECT 1 FROM pg_tables WHERE schemaname = 'gas' AND tablename = 'installation_state'");
        boolean row = table && exists("SELECT 1 FROM gas.installation_state WHERE maintenance_attempt_id = ?::uuid", attempt.toString());
        boolean seed = table && exists("SELECT 1 FROM gas.gateb_maintenance_receipt WHERE attempt_id = ?::uuid AND kind = 'SEED'", attempt.toString());
        if (history && row && seed) {
            return Decision.COMMITTED;
        }
        return !history && !table ? Decision.NOT_COMMITTED : Decision.REFUSE;
    }

    /** §7.4 ARCHIVE_INITIALIZED: archive row, its change-history entry and the receipt, all or none. */
    public Decision classifyArchiveInitialized(Backend attempting, UUID attempt, long confirmMillis) throws SQLException {
        if (!confirmAbsent(attempting, confirmMillis)) {
            return Decision.UNDECIDED_BACKEND_PRESENT;
        }
        List<UUID> rows = uuids("SELECT archive_id FROM gas.archive_instance", true);
        List<UUID> receipts = uuids("SELECT archive_id FROM gas.gateb_maintenance_receipt WHERE attempt_id = '"
                + UUID.fromString(attempt.toString()) + "'::uuid AND kind = 'ARCHIVE_INITIALIZED'", true);
        if (rows.isEmpty() && receipts.isEmpty()) {
            return Decision.NOT_COMMITTED;
        }
        if (rows.size() == 1 && receipts.size() == 1 && rows.get(0).equals(receipts.get(0))
                && exists("SELECT 1 FROM gas.change_history WHERE object_id = ?::uuid", rows.get(0).toString())) {
            return Decision.COMMITTED;
        }
        return Decision.REFUSE;
    }

    /** §7.4 step 2: confirm the attempting backend is gone, terminating it if needed (administrative path only). */
    public boolean confirmAbsent(Backend b, long confirmMillis) throws SQLException {
        if (present(b)) {
            try (PreparedStatement ps = admin.prepareStatement(
                    "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE pid = ? AND backend_start::text = ?")) {
                ps.setInt(1, b.pid());
                ps.setString(2, b.backendStart());
                ps.executeQuery().close();
            }
        }
        long deadline = System.nanoTime() + confirmMillis * 1_000_000L;
        while (present(b)) {
            if (System.nanoTime() - deadline >= 0) {
                localLog.accept("attempting backend " + b + " still present: nothing decided");
                return false;
            }
            sleep(100);
        }
        return true;
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    @FunctionalInterface
    private interface SqlWork {
        void run() throws SQLException;
    }

    private void transaction(SqlWork work) throws SQLException {
        admin.setAutoCommit(false);
        try {
            work.run();
            admin.commit();
        } catch (SQLException | RuntimeException e) {
            try {
                admin.rollback();
            } catch (SQLException ignored) {
                // the outcome is then unknown: §7.4 applies
            }
            throw e;
        } finally {
            try {
                admin.setAutoCommit(true);
            } catch (SQLException ignored) {
                // connection unusable; the next step fails visibly
            }
        }
    }

    private void insertReceipt(UUID receipt, UUID attempt, String kind, String columns, String values, Object... params)
            throws SQLException {
        String statements = "freeze, exclusion and drain recorded in the local log; operator " + cfg.operatorPrincipal();
        boolean override = columns.endsWith("recorded_statements_override");
        String cols = override ? columns.replace("recorded_statements_override", "recorded_statements") : columns + ", recorded_statements";
        String vals = override ? values : values + ", ?";
        Object[] all = override ? params : append(params, statements);
        update("INSERT INTO gas.gateb_maintenance_receipt (receipt_id, attempt_id, kind, database_identity, operator_principal, "
                + cols + ") VALUES (?::uuid, ?::uuid, ?, current_database() || '@' || (SELECT system_identifier::text FROM "
                + "pg_control_system()), ?, " + vals + ")", prepend(new Object[] {receipt.toString(), attempt.toString(), kind,
                cfg.operatorPrincipal()}, all));
    }

    private static Object[] append(Object[] a, Object x) {
        Object[] r = java.util.Arrays.copyOf(a, a.length + 1);
        r[a.length] = x;
        return r;
    }

    private static Object[] prepend(Object[] head, Object[] tail) {
        Object[] r = java.util.Arrays.copyOf(head, head.length + tail.length);
        System.arraycopy(tail, 0, r, head.length, tail.length);
        return r;
    }

    private int update(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = admin.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            return ps.executeUpdate();
        }
    }

    private void exec(String sql) throws SQLException {
        try (var st = admin.createStatement()) {
            st.execute(sql);
        }
    }

    private boolean exists(String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = admin.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private List<UUID> uuids(String sql, boolean tolerateMissingRelation) throws SQLException {
        List<UUID> out = new ArrayList<>();
        try (PreparedStatement ps = admin.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(rs.getObject(1, UUID.class));
            }
        } catch (SQLException e) {
            if (tolerateMissingRelation && "42P01".equals(e.getSQLState())) {
                return out;
            }
            throw e;
        }
        return out;
    }

    /** {mode, installation_id, host_id, maintenance_attempt_id}, or empty before the control migration. */
    private Optional<String[]> singleton() throws SQLException {
        if (!exists("SELECT 1 FROM pg_tables WHERE schemaname = 'gas' AND tablename = 'installation_state'")) {
            return Optional.empty();
        }
        try (PreparedStatement ps = admin.prepareStatement(
                "SELECT mode, installation_id::text, host_id, maintenance_attempt_id::text FROM gas.installation_state");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(new String[] {rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)})
                    : Optional.empty();
        }
    }

    private String databaseIdentity() throws SQLException {
        try (PreparedStatement ps = admin.prepareStatement(
                "SELECT current_database() || '@' || (SELECT system_identifier::text FROM pg_control_system())");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getString(1);
        }
    }

    private String roleFacts(String role) throws SQLException {
        try (PreparedStatement ps = admin.prepareStatement(
                "SELECT rolcanlogin, rolsuper, rolcreaterole FROM pg_roles WHERE rolname = ?")) {
            ps.setString(1, role);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? "login=" + rs.getBoolean(1) + " super=" + rs.getBoolean(2) + " createrole=" + rs.getBoolean(3)
                        : "absent";
            }
        }
    }

    private boolean present(Backend b) {
        try {
            return exists("SELECT 1 FROM pg_stat_activity WHERE pid = ? AND backend_start::text = ?", b.pid(), b.backendStart());
        } catch (SQLException e) {
            return true; // cannot confirm absence: treat as present (fail closed)
        }
    }

    private static String quoteIdent(String id) {
        return "\"" + id.replace("\"", "\"\"") + "\"";
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms); // bounded waits only to observe a named state (contract §12)
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** X-4: releases the exclusive fence by closing it (the tool then exits). */
    @Override
    public void close() throws IOException {
        if (fence != null) {
            fence.close();
        }
    }
}
