package gateb.db;

import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * TEST-ONLY D4-39 CW-2 (GB-IR-02, GAS-GB-PREP-010) defence in depth for the single-connection Flyway candidate: a
 * migration that would run with auto-commit on (outside a transaction, so its history row could not share its commit)
 * is refused before it executes. {@link GatebFlyway} also refuses such a migration before {@code migrate} begins; this
 * callback catches any path that check misses. After each migration it records the migrating backend and transaction
 * id (evidence only; the authoritative membership check is the fresh-session {@code xmin} comparison in the runner).
 */
public final class TransactionBoundaryGuard implements Callback {

    /** {@code version backend=<pid> xact=<id>} per applied migration, for the evidence. */
    public static final List<String> OBSERVED = new CopyOnWriteArrayList<>();

    @Override
    public boolean supports(Event event, Context context) {
        return event == Event.BEFORE_EACH_MIGRATE || event == Event.AFTER_EACH_MIGRATE;
    }

    @Override
    public boolean canHandleInTransaction(Event event, Context context) {
        return true;
    }

    @Override
    public void handle(Event event, Context context) {
        String version = context.getMigrationInfo() == null || context.getMigrationInfo().getVersion() == null ? "?"
                : context.getMigrationInfo().getVersion().getVersion();
        try {
            Connection c = context.getConnection();
            if (event == Event.BEFORE_EACH_MIGRATE && c.getAutoCommit()) {
                throw new FlywayException("TEST-ONLY CW-2: migration " + version + " would run outside a transaction "
                        + "(its history row could not share its commit, E-5); refused");
            }
            if (event == Event.BEFORE_EACH_MIGRATE) {
                // D4-41 CP-02: the bytes about to execute are those admitted (admission-to-execution binding).
                GatebFlyway.verifyAdmitted(context.getMigrationInfo(), context.getConfiguration().getClassLoader());
            }
            if (event == Event.AFTER_EACH_MIGRATE) {
                try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                        "SELECT pg_backend_pid(), pg_current_xact_id_if_assigned()::text")) {
                    rs.next();
                    OBSERVED.add(version + " backend=" + rs.getInt(1) + " xact=" + rs.getString(2) + " autocommit=" + c.getAutoCommit());
                }
            }
        } catch (SQLException e) {
            throw new FlywayException("TEST-ONLY CW-2 guard could not read the migration connection: " + e.getMessage(), e);
        }
    }

    @Override
    public String getCallbackName() {
        return "gateb-cw2-transaction-boundary-guard";
    }
}
