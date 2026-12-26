package org.genealogyarchive.data.ownership;

import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.util.Optional;
import java.util.UUID;

/**
 * Reads the durable installation state (contract s.6.2) together with the Archive ID, in one statement and therefore from
 * one snapshot. It writes nothing. Against the product schema, which has no such state, it fails.
 */
public final class ControlStateReader {

    /** @param archiveId null while no archive is initialized */
    public record ControlState(String mode, String installationId, String hostId, UUID archiveId) {
        boolean ready() {
            return "READY".equals(mode);
        }
    }

    private final JdbcClient jdbc;

    public ControlStateReader(DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
    }

    /** @return empty if no installation state has been recorded */
    public Optional<ControlState> read() {
        return jdbc.sql("""
                SELECT s.mode, s.installation_id, s.host_id, a.archive_id
                  FROM gas.installation_state s LEFT JOIN gas.archive_instance a ON true
                """).query((rs, n) -> new ControlState(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getObject(4, UUID.class))).optional();
    }
}
