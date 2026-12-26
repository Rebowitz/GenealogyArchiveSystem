package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.OwnTransactions.CommitUnknown;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Finding 66-01: where the permission to commit is asked, seen in the JDBC calls. The connection is synthetic; the same
 * orders against PostgreSQL are in {@code C5AdmittedEffectsIT}.
 */
class OwnTransactionsTest {

    private static final class Stopped extends IllegalStateException {
    }

    private final List<String> events = new ArrayList<>();
    private final AtomicBoolean stopped = new AtomicBoolean();
    private Runnable atCommit = () -> { };
    private boolean commitFails;
    private Runnable cut;

    private final OwnTransactions transactions = new OwnTransactions(fake(DataSource.class,
            (p, m, args) -> m.getName().equals("getConnection") ? connection() : other(p, m.getName(), args, m.getReturnType())),
            new CommitPermit() {
                @Override
                public void requirePermitted(String operation) {
                    events.add("permit");
                    if (stopped.get()) {
                        throw new Stopped();
                    }
                }

                @Override
                public Runnable decideCommit(String operation, Runnable cutConnection) {
                    events.add("decide");
                    if (stopped.get()) {
                        throw new Stopped();
                    }
                    cut = cutConnection;
                    return () -> events.add("ended");
                }
            });

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(OwnTransactionsTest.class.getClassLoader(), new Class<?>[] {type}, handler));
    }

    private static Object other(Object proxy, String method, Object[] args, Class<?> returns) {
        return switch (method) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "synthetic";
            default -> returns == boolean.class ? (Object) false : returns == int.class ? (Object) 0 : null;
        };
    }

    private Connection connection() {
        return fake(Connection.class, (p, m, args) -> switch (m.getName()) {
            case "getAutoCommit" -> true;
            case "getTransactionIsolation" -> Connection.TRANSACTION_READ_COMMITTED;
            case "createStatement" -> statement(Statement.class);
            case "prepareStatement" -> statement(PreparedStatement.class);
            case "commit" -> {
                events.add("commit");
                atCommit.run();
                if (commitFails) {
                    throw new SQLException("synthetic: reply lost", "08006");
                }
                yield null;
            }
            case "rollback", "abort" -> {
                events.add(m.getName());
                yield null;
            }
            default -> other(p, m.getName(), args, m.getReturnType());
        });
    }

    /** Every query is the one for the own backend. */
    private static <T extends Statement> T statement(Class<T> type) {
        AtomicBoolean row = new AtomicBoolean(true);
        ResultSet backend = fake(ResultSet.class, (p, m, args) -> switch (m.getName()) {
            case "next" -> row.getAndSet(false);
            case "getInt" -> 7;
            case "getObject" -> OffsetDateTime.parse("2026-12-26T10:00:00Z");
            default -> other(p, m.getName(), args, m.getReturnType());
        });
        return fake(type, (p, m, args) -> m.getName().equals("executeQuery") ? backend
                : other(p, m.getName(), args, m.getReturnType()));
    }

    private String run(Runnable work) {
        return transactions.execute("test", status -> {
            events.add("work");
            work.run();
            return "done";
        });
    }

    @Test
    void f66_01_permissionIsAskedBeforeTheWorkAndImmediatelyBeforeCommit() {
        assertThat(run(() -> TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void beforeCommit(boolean readOnly) {
                events.add("beforeCommit");
            }

            @Override
            public void beforeCompletion() {
                events.add("beforeCompletion");
            }
        }))).isEqualTo("done");
        assertThat(events).containsExactly("permit", "work", "beforeCommit", "beforeCompletion", "decide", "commit", "ended");
    }

    @Test
    void f66_01_aStopKnownAtTheStartPreventsTheWork() {
        stopped.set(true);
        assertThatThrownBy(() -> run(() -> { })).isInstanceOf(Stopped.class);
        assertThat(events).containsExactly("permit", "rollback");
    }

    /** A known rollback: COMMIT is not requested, the outcome is not called unknown and the connection stays usable. */
    @Test
    void f66_01_aStopAfterTheWorkAndItsCallbacksPreventsTheCommit() {
        assertThatThrownBy(() -> run(() -> TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void beforeCompletion() {
                        stopped.set(true);
                    }
                }))).isInstanceOf(Stopped.class);
        assertThat(events).containsExactly("permit", "work", "decide", "rollback");
    }

    @Test
    void f66_01_aCommitCutWhileUnderWayIsReportedAsItEnded() {
        atCommit = () -> cut.run();
        assertThat(run(() -> { })).as("confirmed all the same").isEqualTo("done");
        assertThat(events).containsExactly("permit", "work", "decide", "commit", "abort", "ended");

        events.clear();
        commitFails = true;
        assertThatThrownBy(() -> run(() -> { })).isInstanceOf(CommitUnknown.class);
        assertThat(events).startsWith("permit", "work", "decide", "commit", "abort", "ended").endsWith("abort");
    }
}
