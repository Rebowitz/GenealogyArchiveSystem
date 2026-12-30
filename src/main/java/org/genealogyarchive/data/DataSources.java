package org.genealogyarchive.data;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;

/**
 * Builds the PostgreSQL connection pool from installation configuration. All application tables
 * live in the {@value #APPLICATION_SCHEMA} schema, never in {@code public}.
 */
public final class DataSources {

    /** PostgreSQL schema holding every Genealogy Archive System table. */
    public static final String APPLICATION_SCHEMA = "gas";

    private DataSources() {
    }

    /**
     * @param purpose short label (web, worker, migrate) shown in pg_stat_activity.application_name
     */
    public static HikariDataSource create(DatabaseSettings settings, String purpose) {
        return create(settings, purpose, settings.maxPoolSize());
    }

    public static HikariDataSource create(DatabaseSettings settings, String purpose, int poolSize) {
        return create(settings, purpose, poolSize, Math.min(1, poolSize));
    }

    /** Opens a connection only when one is asked for, never in advance: for work that must know all of its own sessions. */
    public static HikariDataSource createOnDemand(DatabaseSettings settings, String purpose) {
        return create(settings, purpose, settings.maxPoolSize(), 0);
    }

    /**
     * The one further connection of a process that receives uploads, for the renewal of their receivers and nothing else (finding 53-01).
     * However busy the process's ordinary connections are, a renewal does not wait for one of them. It is opened when an upload is first
     * renewed. It does not help while the server is unreachable or accepts no further connection.
     */
    public static HikariDataSource createForRenewals(DatabaseSettings settings, String purpose) {
        return create(settings, purpose + "-renewal", 1, 0);
    }

    private static HikariDataSource create(DatabaseSettings settings, String purpose, int poolSize, int idle) {
        HikariConfig hc = new HikariConfig();
        hc.setJdbcUrl(settings.jdbcUrl());
        hc.setUsername(settings.username());
        hc.setPassword(settings.password().reveal());
        hc.setMaximumPoolSize(poolSize);
        hc.setMinimumIdle(idle);
        hc.setPoolName("gas-" + purpose);
        hc.setSchema(APPLICATION_SCHEMA);
        hc.setConnectionTimeout(10_000);
        // Do not block startup on the database: the web application must start and report
        // "not ready" visibly when PostgreSQL is unavailable.
        hc.setInitializationFailTimeout(-1);
        hc.addDataSourceProperty("ApplicationName", "genealogy-archive-" + purpose);
        return new HikariDataSource(hc);
    }
}
