package org.genealogyarchive.data;

import org.genealogyarchive.people.IdentityProposal;
import org.genealogyarchive.people.IdentityProposal.Step;
import org.genealogyarchive.people.IdentityState;
import org.genealogyarchive.preservation.Restriction;
import org.postgresql.util.PSQLException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** person_identity_proposal (V0026). Rows are never deleted; the database allows only the specified transitions. */
public final class IdentityProposalRepository {

    public static final String OBJECT_TYPE = "person_identity_proposal";

    private static final String SELECT = """
            SELECT i.*, coalesce(pu.username, 'command line') AS proposed_label, coalesce(ru.username, 'command line') AS resolved_label,
                   coalesce(cu.username, 'command line') AS closed_label
              FROM gas.person_identity_proposal i
              LEFT JOIN gas.app_user pu ON pu.user_id = i.proposed_by
              LEFT JOIN gas.app_user ru ON ru.user_id = i.resolved_by
              LEFT JOIN gas.app_user cu ON cu.user_id = i.closed_by
            """;
    private static final RowMapper<IdentityProposal> PROPOSAL = (rs, n) -> new IdentityProposal(Rows.uuid(rs, "proposal_id"),
            Rows.uuid(rs, "person_low_id"), Rows.uuid(rs, "person_high_id"), IdentityState.valueOf(rs.getString("state")),
            step(rs, "proposed_at", "proposed_label", "proposal_rationale"),
            step(rs, "resolved_at", "resolved_label", "resolution_rationale"),
            step(rs, "closed_at", "closed_label", "closing_rationale"), Restriction.valueOf(rs.getString("restriction")),
            Rows.instant(rs, "created_at"), rs.getLong("row_version"));

    private static Step step(ResultSet rs, String at, String label, String rationale) throws SQLException {
        Instant when = Rows.instant(rs, at);
        return when == null ? null : new Step(when, rs.getString(label), rs.getString(rationale));
    }

    /** The trigger of V0026 that refuses a new row without a rationale for a pair that was rejected before (D4-29). */
    private static final String RATIONALE_TRIGGER = "person_identity_reproposal_has_rationale()";
    private static final String INTEGRITY_CONSTRAINT_VIOLATION = "23000";

    /** The pair has a rejected proposal, so a new one needs a rationale (D4-29). The transaction is no longer usable. */
    public static final class RationaleNeededException extends RuntimeException {
        private RationaleNeededException(Throwable cause) {
            super("The pair was rejected before; a new decision needs a rationale", cause);
        }
    }

    private final JdbcClient jdbc;

    public IdentityProposalRepository(DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
    }

    public Optional<IdentityProposal> find(UUID id) {
        return jdbc.sql(SELECT + " WHERE i.proposal_id = :id").param("id", id).query(PROPOSAL).optional();
    }

    public Optional<IdentityProposal> lock(UUID id) {
        LockSequence.Attempt lock = LockSequence.acquire(LockSequence.Level.L5_IDENTITY_PROPOSAL, OBJECT_TYPE, id,
                LockSequence.Mode.UPDATE);
        Optional<IdentityProposal> locked = jdbc.sql(SELECT + " WHERE i.proposal_id = :id FOR UPDATE OF i")
                .param("id", id).query(PROPOSAL).optional();
        lock.result(locked.isPresent());
        return locked;
    }

    /** Every proposal that names any of the Persons, in the order they were made. */
    public List<IdentityProposal> naming(Collection<UUID> persons) {
        if (persons.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(SELECT + " WHERE i.person_low_id IN (:p) OR i.person_high_id IN (:p) ORDER BY i.created_at, i.proposal_id")
                .param("p", List.copyOf(persons)).query(PROPOSAL).list();
    }

    public List<IdentityProposal> ofPair(UUID low, UUID high) {
        return jdbc.sql(SELECT + " WHERE i.person_low_id = :l AND i.person_high_id = :h ORDER BY i.created_at, i.proposal_id")
                .param("l", low).param("h", high).query(PROPOSAL).list();
    }

    /**
     * A new proposal, or a decision made directly. An insert for the same pair in another transaction is waited for.
     *
     * @return false if the pair has an open proposal
     * @throws RationaleNeededException if the pair was rejected before and there is no rationale; any other error is left as it is
     */
    public boolean insert(UUID id, UUID low, UUID high, IdentityState state, String rationale, Instant at, UUID by) {
        LockSequence.Attempt lock = LockSequence.acquire(LockSequence.Level.L5_IDENTITY_PROPOSAL, OBJECT_TYPE, id,
                LockSequence.Mode.UPDATE);
        boolean proposed = state == IdentityState.PROPOSED;
        boolean inserted;
        try {
            inserted = jdbc.sql("""
                INSERT INTO gas.person_identity_proposal (proposal_id, person_low_id, person_high_id, state, proposed_at, proposed_by,
                    proposal_rationale, resolved_at, resolved_by, resolution_rationale, created_at, created_by)
                VALUES (:id, :l, :h, :state, :pat, :pby, :pwhy, :rat, :rby, :rwhy, :at, :by)
                ON CONFLICT (person_low_id, person_high_id) WHERE state IN ('PROPOSED', 'RESOLVED') DO NOTHING
                """).param("id", id).param("l", low).param("h", high).param("state", state.name())
                .param("pat", proposed ? Rows.param(at) : null).param("pby", proposed ? by : null)
                .param("pwhy", proposed ? rationale : null).param("rat", proposed ? null : Rows.param(at))
                .param("rby", proposed ? null : by).param("rwhy", proposed ? null : rationale)
                .param("at", Rows.param(at)).param("by", by).update() == 1;
        } catch (DataAccessException e) {
            throw rationaleNeeded(e) ? new RationaleNeededException(e) : e;
        }
        lock.result(inserted);
        return inserted;
    }

    /** By SQLSTATE and the raising function: other rules of the table use the same SQLSTATE. */
    private static boolean rationaleNeeded(DataAccessException e) {
        return e.getMostSpecificCause() instanceof PSQLException p && INTEGRITY_CONSTRAINT_VIOLATION.equals(p.getSQLState())
                && p.getServerErrorMessage() != null && p.getServerErrorMessage().getWhere() != null
                && p.getServerErrorMessage().getWhere().contains(RATIONALE_TRIGGER);
    }

    /** @return false if the version or state changed meanwhile */
    public boolean resolve(UUID id, long expectedVersion, String rationale, Instant at, UUID by) {
        return jdbc.sql("""
                UPDATE gas.person_identity_proposal SET state = 'RESOLVED', resolved_at = :at, resolved_by = :by,
                       resolution_rationale = :why, row_version = row_version + 1
                 WHERE proposal_id = :id AND row_version = :v AND state = 'PROPOSED'
                """).param("at", Rows.param(at)).param("by", by).param("why", rationale).param("id", id)
                .param("v", expectedVersion).update() == 1;
    }

    /** @return false if the version or state changed meanwhile */
    public boolean reject(UUID id, long expectedVersion, String rationale, Instant at, UUID by) {
        return jdbc.sql("""
                UPDATE gas.person_identity_proposal SET state = 'REJECTED', closed_at = :at, closed_by = :by,
                       closing_rationale = :why, row_version = row_version + 1
                 WHERE proposal_id = :id AND row_version = :v AND state IN ('PROPOSED', 'RESOLVED')
                """).param("at", Rows.param(at)).param("by", by).param("why", rationale).param("id", id)
                .param("v", expectedVersion).update() == 1;
    }
}
