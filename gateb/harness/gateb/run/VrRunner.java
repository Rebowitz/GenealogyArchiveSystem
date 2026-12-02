package gateb.run;

import gateb.db.ScratchWorld;
import gateb.db.SqlScript;
import gateb.run.RunMode.Outcome;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY V-R runner (plan §5.4; contract §10.1; D4-34 OD-6 A). Every capability is exercised only through a session
 * of the role it is credited to (plan §4.4 [GB-N2]); the harness superuser only builds the scratch world. Each
 * capability and each runtime negative is recorded with its statement, result and SQLSTATE; role attributes and
 * memberships are recorded before and after, to show no grant beyond the candidate script.
 * <p>
 * Case outcomes: PASS when the capability works (or the negative is refused with SQLSTATE 42501, or the documented
 * same-role signalling is recorded as present); FAIL when a required capability is refused or a forbidden one works;
 * INVALID when the statement's effective identity is not the credited role.
 */
public final class VrRunner implements ItemRunner {

    @Override
    public String item() {
        return "V-R";
    }

    record Attempt(boolean ok, String sqlState, String detail) {
    }

    @Override
    public void run(Context ctx) throws Exception {
        RunMode.Cases cases = ctx.cases();
        var ev = cases.evidence();
        try (ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ev)) {
            ev.event("settings", Map.copyOf(w.settings()));
            ev.event("roles-before", roleFacts(w));
            try (Connection admin = w.connect(w.admin())) {
                if (!identityIs(w, admin, w.admin().name())) {
                    cases.record(item(), "*", Outcome.INVALID, "administrative connection's effective identity is not the admin role");
                    return;
                }
                // (1) Schema ownership and the Flyway chain run by the admin role itself (ScratchWorld migrated as admin).
                Map<String, Object> one = new LinkedHashMap<>();
                one.put("schemaOwner", scalar(admin, "SELECT nspowner::regrole::text FROM pg_namespace WHERE nspname = 'gas'"));
                one.put("historyInstalledBy", scalar(admin,
                        "SELECT string_agg(DISTINCT installed_by, ',') FROM gas.flyway_schema_history"));
                one.put("migrations", scalar(admin, "SELECT count(*)::text FROM gas.flyway_schema_history WHERE success"));
                one.put("adminSuper", scalar(admin, "SELECT rolsuper::text FROM pg_roles WHERE rolname = current_user"));
                ev.event("V-R-1", one);
                boolean c1 = w.admin().name().equals(one.get("schemaOwner")) && w.admin().name().equals(one.get("historyInstalledBy"))
                        && "false".equals(one.get("adminSuper"));
                cases.record(item(), "1", c1 ? Outcome.PASS : Outcome.FAIL, "schema owner " + one.get("schemaOwner")
                        + ", history installed_by " + one.get("historyInstalledBy") + ", " + one.get("migrations")
                        + " migrations, admin rolsuper " + one.get("adminSuper"));

                // (2) Writes of installation_state and receipts, inside a transaction that is rolled back.
                admin.setAutoCommit(false);
                Attempt state = attempt(admin, "UPDATE gas.installation_state SET changed_at = clock_timestamp()");
                Attempt receipt = attempt(admin, """
                        INSERT INTO gas.gateb_maintenance_receipt (receipt_id, attempt_id, kind, archive_id,
                               database_identity, operator_principal, recorded_statements)
                        VALUES (gen_random_uuid(), gen_random_uuid(), 'ARCHIVE_INITIALIZED', gen_random_uuid(),
                               'V-R capability probe', current_user, 'V-R (2): rolled back')""");
                admin.rollback();
                admin.setAutoCommit(true);
                ev.event("V-R-2", Map.of("installationState", state.toString(), "receipt", receipt.toString()));
                cases.record(item(), "2", state.ok() && receipt.ok() ? Outcome.PASS : Outcome.FAIL,
                        "installation_state update " + state + "; receipt insert " + receipt + " (both rolled back)");

                // (3) LOGIN / NOLOGIN of the runtime role by the admin role (candidate leaves runtime NOLOGIN).
                String rt = SqlScript.quoteIdent(w.runtime().name());
                Attempt login = attempt(admin, "ALTER ROLE " + rt + " LOGIN");
                Attempt nologin = attempt(admin, "ALTER ROLE " + rt + " NOLOGIN");
                Attempt relogin = attempt(admin, "ALTER ROLE " + rt + " LOGIN");
                String canLogin = scalar(admin, "SELECT rolcanlogin::text FROM pg_roles WHERE rolname = '" + w.runtime().name() + "'");
                cases.record(item(), "3", login.ok() && nologin.ok() && relogin.ok() && "true".equals(canLogin)
                        ? Outcome.PASS : Outcome.FAIL, "LOGIN " + login + ", NOLOGIN " + nologin + ", LOGIN " + relogin
                        + "; rolcanlogin " + canLogin);

                // Subjects: two runtime backends, one second-installation backend, the observer on postgres.
                try (Connection rt1 = w.connect(w.runtime(), w.database(), "runtime");
                     Connection rtSame = w.connect(w.runtime(), w.database(), "runtime");
                     Connection rtPeer = w.connect(w.runtime(), w.database(), "runtime-peer");
                     Connection rt2 = w.connect(w.runtime2(), w.database(), "runtime2");
                     Connection obs = w.observerOnPostgres()) {
                    int pRt1 = pid(rt1);
                    int pRtSame = pid(rtSame);
                    int pRt2 = pid(rt2);
                    int pObs = pid(obs);
                    int pAdmin = pid(admin);
                    try (Statement s = rt1.createStatement()) {
                        s.execute("BEGIN");
                        s.execute("SELECT 1"); // idle in transaction: a state the enumeration must show
                    }

                    // (4) Enumeration by the admin role.
                    List<Map<String, Object>> rows = new ArrayList<>();
                    try (Statement s = admin.createStatement(); ResultSet rs = s.executeQuery(
                            "SELECT pid, backend_start::text, usename, state, datname FROM pg_stat_activity "
                                    + "WHERE datname = current_database() ORDER BY pid")) {
                        while (rs.next()) {
                            Map<String, Object> r = new LinkedHashMap<>();
                            r.put("pid", rs.getInt(1));
                            r.put("backend_start", rs.getString(2));
                            r.put("usename", rs.getString(3));
                            r.put("state", rs.getString(4));
                            r.put("datname", rs.getString(5));
                            rows.add(r);
                        }
                    }
                    ev.event("V-R-4", Map.of("enumeratedBy", w.admin().name(), "rows", rows));
                    boolean sawAll = true;
                    StringBuilder seen = new StringBuilder();
                    for (int p : new int[] {pRt1, pRtSame, pRt2}) {
                        Map<String, Object> r = rows.stream().filter(x -> x.get("pid").equals(p)).findFirst().orElse(null);
                        boolean full = r != null && r.get("backend_start") != null && r.get("usename") != null && r.get("state") != null;
                        sawAll &= full;
                        seen.append(p).append(full ? " full" : r == null ? " absent" : " restricted " + r).append("; ");
                    }
                    cases.record(item(), "4", sawAll ? Outcome.PASS : Outcome.FAIL,
                            "pid, backend_start, role and state of runtime, runtime (same role) and second-installation "
                                    + "backends: " + seen);

                    // (5) Termination of this installation's runtime backend; reach to another installation's backend
                    // and to the observer measured (a reach wider than one installation is reported, not accepted).
                    Attempt own = attempt(admin, "SELECT pg_terminate_backend(" + pRt1 + ")");
                    Attempt reachRt2 = attempt(admin, "SELECT pg_terminate_backend(" + pRt2 + ")");
                    Attempt reachObs = attempt(admin, "SELECT pg_cancel_backend(" + pObs + ")");
                    ev.event("V-R-5", Map.of("own", own.toString(), "otherInstallation", reachRt2.toString(),
                            "observer", reachObs.toString()));
                    boolean ownOk = own.ok() && "true".equals(own.detail());
                    boolean narrow = !reachRt2.ok() && !reachObs.ok();
                    cases.record(item(), "5", ownOk && narrow ? Outcome.PASS : Outcome.FAIL,
                            "own runtime backend terminated: " + own + "; other installation's backend: " + reachRt2
                                    + "; observer backend: " + reachObs + (ownOk && !narrow ? " (REACH WIDER THAN ONE "
                                    + "INSTALLATION: owner finding)" : ""));

                    // Runtime negatives, through the runtime role's own (surviving) session.
                    if (!identityIs(w, rtSame, w.runtime().name())) {
                        cases.record(item(), "N", Outcome.INVALID, "runtime connection's effective identity is not the runtime role");
                    } else {
                        Map<String, Attempt> n = new LinkedHashMap<>();
                        n.put("DDL create table", attempt(rtSame, "CREATE TABLE gas.gateb_vr_probe (x int)"));
                        n.put("DDL alter table", attempt(rtSame, "ALTER TABLE gas.file_operation ADD COLUMN gateb_vr int"));
                        n.put("write installation_state", attempt(rtSame, "UPDATE gas.installation_state SET changed_at = clock_timestamp()"));
                        n.put("insert receipt", attempt(rtSame, "INSERT INTO gas.gateb_maintenance_receipt (receipt_id, attempt_id, kind, "
                                + "archive_id, database_identity, operator_principal, recorded_statements) VALUES (gen_random_uuid(), "
                                + "gen_random_uuid(), 'ARCHIVE_INITIALIZED', gen_random_uuid(), 'x', 'x', 'x')"));
                        n.put("role admin (other role)", attempt(rtSame, "ALTER ROLE " + SqlScript.quoteIdent(w.runtime2().name()) + " NOLOGIN"));
                        n.put("create role", attempt(rtSame, "CREATE ROLE gateb_vr_probe_role"));
                        n.put("signal admin backend", attempt(rtSame, "SELECT pg_terminate_backend(" + pAdmin + ")"));
                        n.put("signal other installation", attempt(rtSame, "SELECT pg_cancel_backend(" + pRt2 + ")"));
                        String signalMember = scalar(rtSame, "SELECT pg_has_role(current_user, 'pg_signal_backend', 'MEMBER')::text");
                        boolean allRefused = n.values().stream().noneMatch(Attempt::ok);
                        // The default same-role signalling capability: recorded as present, a supported-program rule.
                        // Another backend of the same role (never the calling session itself).
                        Attempt sameRole = attempt(rtSame, "SELECT pg_cancel_backend(" + pid(rtPeer) + ")");
                        Map<String, Object> neg = new LinkedHashMap<>();
                        n.forEach((k, v) -> neg.put(k, v.toString()));
                        neg.put("pg_signal_backend member", signalMember);
                        neg.put("same-role signalling (documented, not a boundary)", sameRole.toString());
                        ev.event("V-R-N", neg);
                        cases.record(item(), "N", allRefused && "false".equals(signalMember) ? Outcome.PASS : Outcome.FAIL,
                                "forbidden runtime capabilities " + (allRefused ? "all refused" : "NOT all refused: " + n)
                                        + "; pg_signal_backend member " + signalMember + "; same-role signalling recorded: " + sameRole);
                    }
                }
                ev.event("roles-after", roleFacts(w));
            }
        }
    }

    private static boolean identityIs(ScratchWorld w, Connection c, String role) throws SQLException {
        Map<String, Object> f = w.record(c, "identity-check");
        return role.equals(f.get("session_user")) && role.equals(f.get("current_user"))
                && Boolean.FALSE.equals(f.get("session_rolsuper"));
    }

    static Attempt attempt(Connection c, String sql) {
        try (Statement s = c.createStatement()) {
            boolean rs = s.execute(sql);
            String detail = "ok";
            if (rs) {
                try (ResultSet r = s.getResultSet()) {
                    detail = r.next() ? String.valueOf(r.getObject(1)) : "no row";
                }
            }
            return new Attempt(true, null, detail);
        } catch (SQLException e) {
            return new Attempt(false, e.getSQLState(), e.getMessage().lines().findFirst().orElse(""));
        }
    }

    static String scalar(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    static int pid(Connection c) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT pg_backend_pid()")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static Map<String, Object> roleFacts(ScratchWorld w) throws SQLException {
        Map<String, Object> out = new LinkedHashMap<>();
        try (Connection c = w.superConnection("postgres"); PreparedStatement p = c.prepareStatement("""
                SELECT r.rolname, r.rolsuper, r.rolcreaterole, r.rolcreatedb, r.rolcanlogin, r.rolreplication, r.rolbypassrls,
                       (SELECT string_agg(g.rolname || '(admin=' || m.admin_option || ',inherit=' || m.inherit_option
                               || ',set=' || m.set_option || ')', ',' ORDER BY g.rolname)
                          FROM pg_auth_members m JOIN pg_roles g ON g.oid = m.roleid WHERE m.member = r.oid) AS member_of
                  FROM pg_roles r WHERE r.rolname = ANY(?) ORDER BY r.rolname""")) {
            p.setArray(1, c.createArrayOf("text", new Object[] {w.admin().name(), w.runtime().name(), w.observer().name(),
                    w.runtime2().name()}));
            try (ResultSet rs = p.executeQuery()) {
                while (rs.next()) {
                    out.put(rs.getString(1), "super=" + rs.getBoolean(2) + " createrole=" + rs.getBoolean(3) + " createdb="
                            + rs.getBoolean(4) + " login=" + rs.getBoolean(5) + " replication=" + rs.getBoolean(6)
                            + " bypassrls=" + rs.getBoolean(7) + " memberOf=" + rs.getString(8));
                }
            }
        }
        return out;
    }

    @Override
    public String toString() {
        return "V-R";
    }
}
