package gateb.run;

import gateb.app.RecordingDataSource;
import gateb.app.ScratchApp;
import gateb.db.ScratchWorld;
import gateb.run.RunMode.Outcome;
import org.genealogyarchive.data.EffectOwnerTokens;
import org.genealogyarchive.data.EffectOwnerTokens.Owner;
import org.genealogyarchive.data.OutermostTransactions;
import org.genealogyarchive.data.Transactions;
import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.OperationState;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * TEST-ONLY F-T runner (plan §5.9 F-T; contract T-1, T-4, T-6 "Outermost transactions"). The subject is the
 * prototype's token component ({@link EffectOwnerTokens}) over the runtime role, with the ordinary Spring
 * {@code TransactionTemplate} of the accepted {@code Transactions} helper as the enclosing transaction.
 * <ul>
 *   <li><b>nested-tx</b>: T-1, T-4 and T-6 each invoked inside an outer transaction on the same thread and the same
 *       DataSource. Nesting is established by the outer transaction's own statement on its bound connection (its
 *       backend pid) and Spring's active-transaction state; otherwise the case is INVALID.</li>
 *   <li><b>nested-edt</b>: the same inside an outer transaction that holds a content row lock (Ct, {@code FOR SHARE}
 *       on {@code file_content}).</li>
 *   <li>Evidence for each nested call: the refusal; the SQL issued during the call, captured by a recording
 *       DataSource (must be none); relation locks on {@code file_operation} held by the outer backend after the call
 *       (must be none); the outer transaction is then <b>committed</b>, and an independent observer reads the token row
 *       (must be unchanged), so a write could not hide in a rollback.</li>
 *   <li><b>outermost</b>: T-1, T-4 and T-6 each commit on their own and are visible to the observer immediately after
 *       return; a T-6 against a changed interval and a T-1 against a set token roll back with no change and no event.</li>
 * </ul>
 */
public final class FtRunner implements ItemRunner {

    @Override
    public String item() {
        return "F-T";
    }

    @Override
    public void run(Context ctx) throws Exception {
        RunMode.Cases cases = ctx.cases();
        var ev = cases.evidence();
        Path tmp = Files.createTempDirectory("gateb-ft");
        try (ScratchWorld w = ScratchWorld.create(ctx.repositoryRoot(), ev); ScratchApp app = ScratchApp.create(w, tmp, 4);
             Connection observer = w.connect(w.observer(), w.database(), "observer-reads-named-tables")) {
            ev.event("settings", Map.copyOf(w.settings()));
            // Subject rows: one completed INGEST operation and its content (manufactured bytes).
            FileOperation received = app.receive("ft-subject", "F-T manufactured bytes".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            app.preservation().processor().process(received.operationId(), () -> { });
            FileOperation subject = app.operation(received.operationId());
            if (subject.state() != OperationState.COMPLETED || subject.contentId() == null) {
                cases.record(item(), "*", Outcome.INVALID, "subject operation not established: " + subject.state());
                return;
            }
            UUID op = subject.operationId();
            UUID content = subject.contentId();

            RecordingDataSource rec = new RecordingDataSource(app.ds);
            EffectOwnerTokens tokens = new EffectOwnerTokens(rec, app.preservation().context().operations(),
                    w.seed().installationId(), w.seed().hostId());
            TransactionTemplate outer = Transactions.template(rec);
            JdbcClient jdbc = JdbcClient.create(rec);
            Owner me = app.selfOwner();

            // A token held by a previous interval, so T-4 and T-6 have an exact interval to act on.
            UUID held = UUID.randomUUID();
            if (!tokens.acquire(op, me, held).changed()) {
                cases.record(item(), "*", Outcome.INVALID, "could not establish the starting token");
                return;
            }
            Map<String, Supplier<Object>> calls = new LinkedHashMap<>();
            calls.put("T-1", () -> tokens.acquire(op, me, UUID.randomUUID()));
            calls.put("T-4", () -> tokens.release(op, held));
            calls.put("T-6", () -> tokens.reclaim(op, held, me, UUID.randomUUID(), 1000));

            for (String variant : List.of("nested-tx", "nested-edt")) {
                List<String> failures = new ArrayList<>();
                List<String> invalid = new ArrayList<>();
                for (var call : calls.entrySet()) {
                    String before = tokenRow(observer, op);
                    Map<String, Object> e = new LinkedHashMap<>();
                    outer.executeWithoutResult(status -> {
                        Integer outerPid = jdbc.sql("SELECT pg_backend_pid()").query(Integer.class).single();
                        if ("nested-edt".equals(variant)) {
                            jdbc.sql("SELECT content_id FROM gas.file_content WHERE content_id = :c FOR SHARE")
                                    .param("c", content).query(UUID.class).single();
                        }
                        boolean nested = TransactionSynchronizationManager.isActualTransactionActive();
                        rec.start();
                        String result;
                        try {
                            result = "returned " + call.getValue().get();
                        } catch (OutermostTransactions.NotOutermostException ex) {
                            result = "refused: NotOutermostException";
                        } catch (RuntimeException ex) {
                            result = "error: " + ex;
                        }
                        List<RecordingDataSource.Sql> sql = rec.stop();
                        List<String> locks = jdbc.sql("""
                                SELECT mode FROM pg_locks WHERE pid = pg_backend_pid() AND locktype = 'relation'
                                   AND relation = 'gas.file_operation'::regclass ORDER BY mode""").query(String.class).list();
                        e.put("outerPid", outerPid);
                        e.put("nestedEstablished", nested);
                        e.put("result", result);
                        e.put("sqlDuringCall", sql.stream().map(x -> x.method() + ":" + x.text()).toList());
                        e.put("fileOperationRelationLocksAfterCall", locks);
                    }); // committed: any write made by the nested call would now be durable
                    String after = tokenRow(observer, op);
                    e.put("tokenBefore", before);
                    e.put("tokenAfterOuterCommit", after);
                    ev.event("F-T " + variant + " " + call.getKey(), e);
                    if (!Boolean.TRUE.equals(e.get("nestedEstablished")) || e.get("outerPid") == null) {
                        invalid.add(call.getKey() + ": nesting not established");
                    } else if (!String.valueOf(e.get("result")).startsWith("refused")
                            || !((List<?>) e.get("sqlDuringCall")).isEmpty()
                            || !((List<?>) e.get("fileOperationRelationLocksAfterCall")).isEmpty()
                            || !before.equals(after)) {
                        failures.add(call.getKey() + ": " + e);
                    }
                }
                if (!invalid.isEmpty()) {
                    cases.record(item(), variant, Outcome.INVALID, String.join("; ", invalid));
                } else {
                    cases.record(item(), variant, failures.isEmpty() ? Outcome.PASS : Outcome.FAIL, failures.isEmpty()
                            ? "T-1, T-4, T-6 each refused with no SQL issued, no file_operation lock, token unchanged after "
                            + "the outer transaction committed" : "nested invocation not refused cleanly: " + failures);
                }
            }

            // Outermost: each commits on its own and is visible at once; changed-interval attempts roll back.
            List<String> problems = new ArrayList<>();
            UUID interval2 = UUID.randomUUID();
            var reclaim = tokens.reclaim(op, held, me, interval2, 1000);
            String afterReclaim = tokenRow(observer, op);
            if (reclaim.outcome() != EffectOwnerTokens.ReclaimOutcome.RECLAIMED || !afterReclaim.endsWith(interval2.toString())
                    || reclaimEvents(observer, op) != 1) {
                problems.add("T-6 commit not visible: " + reclaim + " row " + afterReclaim);
            }
            var stale = tokens.reclaim(op, held, me, UUID.randomUUID(), 1000);
            if (stale.outcome() != EffectOwnerTokens.ReclaimOutcome.TOKEN_CHANGED || !tokenRow(observer, op).equals(afterReclaim)
                    || reclaimEvents(observer, op) != 1) {
                problems.add("T-6 on a changed interval did not roll back cleanly: " + stale);
            }
            var busyAcquire = tokens.acquire(op, me, UUID.randomUUID());
            if (busyAcquire.changed() || !tokenRow(observer, op).equals(afterReclaim)) {
                problems.add("T-1 on a set token changed it");
            }
            var release = tokens.release(op, interval2);
            if (!release.changed() || !tokenRow(observer, op).equals("null")) {
                problems.add("T-4 release not visible: " + tokenRow(observer, op));
            }
            UUID interval3 = UUID.randomUUID();
            var acquire = tokens.acquire(op, me, interval3);
            if (!acquire.changed() || !tokenRow(observer, op).endsWith(interval3.toString())) {
                problems.add("T-1 acquire not visible");
            }
            tokens.release(op, interval3);
            ev.event("F-T outermost", Map.of("reclaim", reclaim.toString(), "stale", stale.toString(), "acquireOnSet",
                    String.valueOf(busyAcquire.changed()), "release", String.valueOf(release.changed()), "acquire",
                    String.valueOf(acquire.changed()), "problems", problems));
            cases.record(item(), "outermost", problems.isEmpty() ? Outcome.PASS : Outcome.FAIL, problems.isEmpty()
                    ? "T-1, T-4, T-6 each committed independently and were visible to the observer at once; T-6 on a "
                    + "changed interval and T-1 on a set token changed nothing" : String.join("; ", problems));
        }
    }

    private static String tokenRow(Connection observer, UUID op) throws Exception {
        try (PreparedStatement p = observer.prepareStatement(
                "SELECT effect_interval_id FROM gas.file_operation WHERE operation_id = ?")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return String.valueOf(rs.getObject(1));
            }
        }
    }

    /** EFFECT_OWNER_RECLAIMED events of the operation, read by the independent observer. */
    private static int reclaimEvents(Connection observer, UUID op) throws Exception {
        try (PreparedStatement p = observer.prepareStatement("SELECT count(*) FROM gas.file_operation_event "
                + "WHERE operation_id = ? AND detail LIKE 'EFFECT_OWNER_RECLAIMED%'")) {
            p.setObject(1, op);
            try (ResultSet rs = p.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
