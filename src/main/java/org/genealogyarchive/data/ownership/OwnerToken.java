package org.genealogyarchive.data.ownership;

import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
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
        return sql.param("instance", instance).param("host", host).param("pid", pid)
                .param("started", startedAt.atOffset(ZoneOffset.UTC)).param("process", processId.toString())
                .param("interval", interval);
    }
}
