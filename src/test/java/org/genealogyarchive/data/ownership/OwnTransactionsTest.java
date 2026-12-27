package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.OwnTransactions.CommitUnknown;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.postgresql.util.ServerErrorMessage;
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
 * Finding 66-01 and the OD-4 supplement: where the permission to commit is asked, and that COMMIT is requested nowhere
 * else, seen in the JDBC calls. The connection is synthetic, but like the PostgreSQL driver it commits an open transaction
 * when auto-commit is restored. The same orders against PostgreSQL are in {@code C5AdmittedEffectsIT}.
 */
class OwnTransactionsTest {

    private static final class Stopped extends IllegalStateException {
    }

    private final List<String> events = new ArrayList<>();
    private final AtomicBoolean stopped = new AtomicBoolean();
    private Runnable atCommit = () -> { };
    private boolean commitFails;
    /** The failure of the commit; null for a lost connection. */
    private SQLException commitFailure;
    private boolean rollbackFails;
    private boolean abortFails;
    /** The synthetic connection has a transaction that has neither ended nor lost its connection. */
    private boolean inTransaction;

    private final OwnTransactions transactions = new OwnTransactions(fake(DataSource.class,
            (p, m, args) -> m.getName().equals("getConnection") ? connection() : other(p, m.getName(), args, m.getReturnType())),
            operation -> {
                events.add("permit");
                if (stopped.get()) {
                    throw new Stopped();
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
                    throw commitFailure != null ? commitFailure
                            : new SQLException("synthetic: not sent, or its reply lost", "08006");
                }
                inTransaction = false;
                yield null;
            }
            case "rollback" -> {
                if (inTransaction) {
                    events.add("rollback");
                    if (rollbackFails) {
                        throw new SQLException("synthetic: not rolled back", "08006");
                    }
                    inTransaction = false;
                }
                yield null;
            }
            case "abort" -> {
                events.add("abort");
                if (abortFails) {
                    throw new SQLException("synthetic: not closed");
                }
                inTransaction = false;
                yield null;
            }
            case "setAutoCommit" -> {
                if ((boolean) args[0] && inTransaction) {
                    events.add("commit by auto-commit");
                }
                inTransaction = false;
                yield null;
            }
            case "close" -> {
                events.add("close");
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
            inTransaction = true;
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
        assertThat(events).containsExactly("permit", "work", "beforeCommit", "beforeCompletion", "permit", "commit", "close");
    }

    @Test
    void f66_01_aStopKnownAtTheStartPreventsTheWork() {
        stopped.set(true);
        assertThatThrownBy(() -> run(() -> { })).isInstanceOf(Stopped.class);
        assertThat(events).containsExactly("permit", "close");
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
        assertThat(events).containsExactly("permit", "work", "permit", "rollback", "close");
    }

    /** Authorized first: COMMIT is requested once although the stop is known by then, and is reported as it ended. */
    @Test
    void a69_anAuthorizedCommitIsRequestedOnceAndReportedAsItEnded() {
        atCommit = () -> stopped.set(true);
        assertThat(run(() -> { })).isEqualTo("done");
        assertThat(events).containsExactly("permit", "work", "permit", "commit", "close");

        events.clear();
        stopped.set(false);
        commitFails = true;
        assertThatThrownBy(() -> run(() -> { })).isInstanceOf(CommitUnknown.class);
        assertThat(events).containsExactly("permit", "work", "permit", "commit", "rollback", "abort", "close");
    }

    private static PSQLException reply(String severity, String state) {
        return new PSQLException(new ServerErrorMessage("S" + severity + "\0C" + state + "\0Msynthetic\0"));
    }

    /** C9 (condition of the C4 acceptance): the server's own ERROR reply to the COMMIT means it was rolled back. */
    @Test
    void c9_aCommitRejectedByTheServerIsAnOrdinaryRollback() {
        commitFails = true;
        commitFailure = reply("ERROR", "23514");
        assertThatThrownBy(() -> run(() -> { })).isNotInstanceOf(CommitUnknown.class).hasRootCause(commitFailure);
        assertThat(events).containsOnlyOnce("commit").doesNotContain("commit by auto-commit");
        assertThat(events.get(events.size() - 1)).isEqualTo("close");
    }

    /** A backend that ends, an error of the driver and a localized severity say nothing certain about the COMMIT. */
    @Test
    void c9_everyOtherFailureOfTheCommitStaysUnknown() {
        commitFails = true;
        for (SQLException failure : List.of(reply("FATAL", "57P01"), reply("PANIC", "XX000"), reply("FEHLER", "23514"),
                new PSQLException("synthetic: refused by the driver", PSQLState.IN_FAILED_SQL_TRANSACTION),
                new SQLException("synthetic: refused at COMMIT", "40001"))) {
            commitFailure = failure;
            assertThatThrownBy(() -> run(() -> { })).as(failure.toString()).isInstanceOf(CommitUnknown.class);
        }
    }

    /** The COMMIT succeeded; an ERROR that a callback meets afterwards is not its answer. */
    @Test
    void c9_anErrorAfterTheCommitIsNotTakenForItsRejection() {
        assertThatThrownBy(() -> run(() -> TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        throw new IllegalStateException(reply("ERROR", "23514"));
                    }
                }))).isInstanceOf(CommitUnknown.class);
        assertThat(events).containsOnlyOnce("commit");
    }

    /** Supplement B, H: the authorization is used once, even if neither a rollback nor closing the connection succeeds. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a69_anUnconfirmedCommitIsNeverRepeated(boolean rollbackFailsToo) {
        commitFails = true;
        abortFails = true;
        rollbackFails = rollbackFailsToo;
        assertThatThrownBy(() -> run(() -> { })).isInstanceOf(CommitUnknown.class);
        assertThat(events).startsWith("permit", "work", "permit", "commit", "rollback", "abort").containsOnlyOnce("commit")
                .doesNotContain("commit by auto-commit");
        assertThat(events.contains("close")).as("a connection still in the transaction is not used again").isEqualTo(!rollbackFailsToo);
    }

    /** Supplement C: refused is refused, even if neither the rollback nor closing the connection succeeds. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a69_aRefusedCommitIsNeverRequestedWhateverElseFails(boolean cannotBeClosed) {
        rollbackFails = true;
        abortFails = cannotBeClosed;
        assertThatThrownBy(() -> run(() -> stopped.set(true))).isInstanceOf(RuntimeException.class)
                .isNotInstanceOf(CommitUnknown.class);
        assertThat(events).startsWith("permit", "work", "permit", "rollback", "rollback", "abort")
                .doesNotContain("commit", "commit by auto-commit");
        assertThat(events.contains("close")).as("a connection still in the transaction is not used again").isEqualTo(!cannotBeClosed);
        assertThat(TransactionSynchronizationManager.getResourceMap()).isEmpty();
    }

    /** Supplement B: the authorization covers no statement after the commit, and a refusal none after the rollback. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void a69_statementsOfACallbackAfterCompletionAreRolledBack(boolean refused) {
        Runnable work = () -> TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void beforeCompletion() {
                stopped.set(refused);
            }

            @Override
            public void afterCompletion(int status) {
                events.add("statement");
                inTransaction = true;
            }
        });
        if (refused) {
            assertThatThrownBy(() -> run(work)).isInstanceOf(Stopped.class);
        } else {
            assertThat(run(work)).isEqualTo("done");
        }
        assertThat(events).containsExactly("permit", "work", "permit", refused ? "rollback" : "commit", "statement",
                "rollback", "close");
    }
}
