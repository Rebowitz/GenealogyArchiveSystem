package org.genealogyarchive.data.ownership;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The complete durable effect-owner token of {@code file_operation} (contract s.5.4): all six fields, never a part of
 * them. Every comparison in this package uses {@link #IS_FREE} or {@link #IS_THIS}, which name all six columns.
 */
public record OwnerToken(UUID instance, String host, long pid, Instant startedAt, ProcessIdentity processId, UUID interval) {

    private static final String COLUMNS = "(effect_owner_instance, effect_owner_host, effect_owner_pid,"
            + " effect_owner_started_at, effect_owner_process_id, effect_interval_id)";

    /** SQL condition: no token is recorded (all six fields null). */
    static final String IS_FREE = COLUMNS + " IS NOT DISTINCT FROM (NULL, NULL, NULL, NULL, NULL, NULL)";

    /** SQL condition: exactly this token is recorded; parameters from {@link #bind}. */
    static final String IS_THIS = COLUMNS + " IS NOT DISTINCT FROM (CAST(:instance AS uuid), CAST(:host AS text),"
            + " CAST(:pid AS bigint), CAST(:started AS timestamptz), CAST(:process AS text), CAST(:interval AS uuid))";

    /** As {@link #IS_THIS} for a former owner's token, beside a new one in the same statement; parameters from {@link #bindFormer}. */
    static final String IS_FORMER = IS_THIS.replace("(:", "(:former_");

    /** SQL assignment of this token; parameters from {@link #bind}. */
    static final String SET_THIS = """
            effect_owner_instance = CAST(:instance AS uuid), effect_owner_host = CAST(:host AS text),
            effect_owner_pid = CAST(:pid AS bigint), effect_owner_started_at = CAST(:started AS timestamptz),
            effect_owner_process_id = CAST(:process AS text), effect_interval_id = CAST(:interval AS uuid)""";

    /** SQL assignment clearing the token. */
    static final String SET_FREE = """
            effect_owner_instance = NULL, effect_owner_host = NULL, effect_owner_pid = NULL,
            effect_owner_started_at = NULL, effect_owner_process_id = NULL, effect_interval_id = NULL""";

    public OwnerToken {
        Objects.requireNonNull(instance, "instance");
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(startedAt, "startedAt");
        Objects.requireNonNull(processId, "processId");
        Objects.requireNonNull(interval, "interval");
        if (processId.pid() != pid) {
            throw new IllegalArgumentException("Token PID " + pid + " does not match its process identity " + processId);
        }
        if (!startedAt.equals(startedAt.truncatedTo(ChronoUnit.MICROS))) {
            throw new IllegalArgumentException("A token's start time has at most microsecond precision");
        }
    }

    StatementSpec bind(StatementSpec sql) {
        return bind(sql, "");
    }

    StatementSpec bindFormer(StatementSpec sql) {
        return bind(sql, "former_");
    }

    private StatementSpec bind(StatementSpec sql, String prefix) {
        return sql.param(prefix + "instance", instance).param(prefix + "host", host).param(prefix + "pid", pid)
                .param(prefix + "started", startedAt.atOffset(ZoneOffset.UTC)).param(prefix + "process", processId.toString())
                .param(prefix + "interval", interval);
    }

    /**
     * The token recorded on an operation.
     *
     * @return empty if none is recorded, or there is no such operation
     * @throws IllegalArgumentException if one is recorded that is not a complete canonical token of a supported version
     */
    static Optional<OwnerToken> recordedOn(JdbcClient jdbc, UUID operationId) {
        return jdbc.sql("SELECT effect_owner_instance, effect_owner_host, effect_owner_pid, effect_owner_started_at,"
                        + " effect_owner_process_id, effect_interval_id FROM gas.file_operation WHERE operation_id = :op AND NOT ("
                        + IS_FREE + ")").param("op", operationId)
                .query((rs, n) -> new Recorded(rs.getObject(1, UUID.class), rs.getString(2), rs.getObject(3, Long.class),
                        rs.getObject(4, OffsetDateTime.class), rs.getString(5), rs.getObject(6, UUID.class))).optional()
                .map(Recorded::token);
    }

    private record Recorded(UUID instance, String host, Long pid, OffsetDateTime startedAt, String process, UUID interval) {
        private OwnerToken token() {
            if (instance == null || host == null || pid == null || startedAt == null || interval == null) {
                throw new IllegalArgumentException("An incomplete token is recorded");
            }
            return new OwnerToken(instance, host, pid, startedAt.toInstant(), ProcessIdentity.parse(process), interval);
        }
    }
}
