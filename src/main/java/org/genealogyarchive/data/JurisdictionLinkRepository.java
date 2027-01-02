package org.genealogyarchive.data;

import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.places.JurisdictionBasis;
import org.genealogyarchive.places.JurisdictionKind;
import org.genealogyarchive.places.JurisdictionLink;
import org.genealogyarchive.places.LinkLifecycle;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** jurisdiction_link (V0027). Rows are never deleted. */
public final class JurisdictionLinkRepository {

    public static final String OBJECT_TYPE = "jurisdiction_link";

    private static final String COLUMNS = """
            l.jurisdiction_link_id, l.place_id, l.jurisdiction_place_id, l.jurisdiction_kind, l.basis, l.valid_from_date_id,
            l.valid_to_date_id, l.record_id, l.citation_id, l.note, l.lifecycle, l.created_at, l.row_version""";

    /** The correctable values of a link as stored. */
    public record LinkFields(JurisdictionKind kind, JurisdictionBasis basis, UUID validFromDateId, UUID validToDateId,
                             Provenance provenance) {
    }

    /** A link with its stored references. For the services only: no reader gets the references unfiltered. */
    public record StoredLink(JurisdictionLink link, Provenance provenance) {
    }

    private record Row(UUID id, UUID place, UUID jurisdiction, LinkFields f, LinkLifecycle lifecycle, Instant createdAt,
                       long version) {
    }

    private static final RowMapper<Row> ROW = (rs, n) -> new Row(Rows.uuid(rs, "jurisdiction_link_id"), Rows.uuid(rs, "place_id"),
            Rows.uuid(rs, "jurisdiction_place_id"), new LinkFields(JurisdictionKind.valueOf(rs.getString("jurisdiction_kind")),
            JurisdictionBasis.valueOf(rs.getString("basis")), Rows.uuid(rs, "valid_from_date_id"), Rows.uuid(rs, "valid_to_date_id"),
            new Provenance(Rows.uuid(rs, "record_id"), Rows.uuid(rs, "citation_id"), rs.getString("note"))),
            LinkLifecycle.valueOf(rs.getString("lifecycle")), Rows.instant(rs, "created_at"), rs.getLong("row_version"));

    private final JdbcClient jdbc;
    private final HistoricalDateRepository dates;

    public JurisdictionLinkRepository(DataSource dataSource, HistoricalDateRepository dates) {
        this.jdbc = JdbcClient.create(dataSource);
        this.dates = dates;
    }

    private List<StoredLink> withDates(List<Row> rows) {
        Set<UUID> ids = new HashSet<>();
        for (Row r : rows) {
            ids.add(r.f().validFromDateId());
            ids.add(r.f().validToDateId());
        }
        ids.remove(null);
        Map<UUID, StoredHistoricalDate> stored = dates.findAll(ids);
        return rows.stream().map(r -> new StoredLink(new JurisdictionLink(r.id(), r.place(), r.jurisdiction(), r.f().kind(), r.f().basis(),
                PersonRepository.date(stored, r.f().validFromDateId()), PersonRepository.date(stored, r.f().validToDateId()),
                r.lifecycle(), r.createdAt(), r.version()), r.f().provenance())).toList();
    }

    public Optional<StoredLink> find(UUID id) {
        return withDates(jdbc.sql("SELECT " + COLUMNS + " FROM gas.jurisdiction_link l WHERE l.jurisdiction_link_id = :id")
                .param("id", id).query(ROW).list()).stream().findFirst();
    }

    /** What the Places lie within, withdrawn links included, in the order they were entered. */
    public List<StoredLink> ofPlaces(Collection<UUID> placeIds) {
        return placeIds.isEmpty() ? List.of() : withDates(jdbc.sql("SELECT " + COLUMNS + """
                 FROM gas.jurisdiction_link l WHERE l.place_id IN (:p) ORDER BY l.created_at, l.jurisdiction_link_id
                """).param("p", List.copyOf(placeIds)).query(ROW).list());
    }

    /** What lies, or is said to have lain, within the Place, in the order it was entered. */
    public List<StoredLink> within(UUID jurisdictionPlaceId) {
        return withDates(jdbc.sql("SELECT " + COLUMNS + """
                 FROM gas.jurisdiction_link l WHERE l.jurisdiction_place_id = :p ORDER BY l.created_at, l.jurisdiction_link_id
                """).param("p", jurisdictionPlaceId).query(ROW).list());
    }

    /** Every link in force between Places that are not deleted, on any way upwards from the Place. */
    public List<JurisdictionLink> upwardsFrom(UUID placeId) {
        return withDates(jdbc.sql("""
                WITH RECURSIVE valid AS (
                    SELECT x.jurisdiction_link_id, x.place_id, x.jurisdiction_place_id FROM gas.jurisdiction_link x
                      JOIN gas.place a ON a.place_id = x.place_id AND a.lifecycle = 'ACTIVE'
                      JOIN gas.place b ON b.place_id = x.jurisdiction_place_id AND b.lifecycle = 'ACTIVE'
                     WHERE x.lifecycle = 'ACTIVE'),
                up (place_id) AS (
                    SELECT CAST(:p AS uuid) UNION SELECT v.jurisdiction_place_id FROM valid v JOIN up ON up.place_id = v.place_id)
                SELECT\s""" + COLUMNS + """
                 FROM gas.jurisdiction_link l
                 WHERE l.jurisdiction_link_id IN (SELECT v.jurisdiction_link_id FROM valid v JOIN up ON up.place_id = v.place_id)
                 ORDER BY l.created_at, l.jurisdiction_link_id
                """).param("p", placeId).query(ROW).list()).stream().map(StoredLink::link).toList();
    }

    public void insert(UUID id, UUID placeId, UUID jurisdictionPlaceId, LinkFields f, Instant at, UUID by) {
        bind(jdbc.sql("""
                INSERT INTO gas.jurisdiction_link (jurisdiction_link_id, place_id, jurisdiction_place_id, jurisdiction_kind, basis,
                    valid_from_date_id, valid_to_date_id, record_id, citation_id, note, created_at, created_by)
                VALUES (:id, :place, :jurisdiction, :kind, :basis, :from, :to, :record, :citation, :note, :at, :by)
                """), f).param("id", id).param("place", placeId).param("jurisdiction", jurisdictionPlaceId)
                .param("at", Rows.param(at)).param("by", by).update();
    }

    /** @return false if the version changed meanwhile */
    public boolean update(UUID id, long expectedVersion, LinkFields f) {
        return bind(jdbc.sql("""
                UPDATE gas.jurisdiction_link SET jurisdiction_kind = :kind, basis = :basis, valid_from_date_id = :from,
                       valid_to_date_id = :to, record_id = :record, citation_id = :citation, note = :note,
                       row_version = row_version + 1
                 WHERE jurisdiction_link_id = :id AND row_version = :v
                """), f).param("id", id).param("v", expectedVersion).update() == 1;
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec s, LinkFields f) {
        return s.param("kind", f.kind().name()).param("basis", f.basis().name()).param("from", f.validFromDateId())
                .param("to", f.validToDateId()).param("record", f.provenance().recordId())
                .param("citation", f.provenance().citationId()).param("note", f.provenance().note());
    }

    /** @return false if the version changed meanwhile */
    public boolean withdraw(UUID id, long expectedVersion, Instant at, UUID by) {
        return jdbc.sql("""
                UPDATE gas.jurisdiction_link SET lifecycle = 'WITHDRAWN', withdrawn_at = :at, withdrawn_by = :by,
                       row_version = row_version + 1
                 WHERE jurisdiction_link_id = :id AND row_version = :v AND lifecycle = 'ACTIVE'
                """).param("at", Rows.param(at)).param("by", by).param("id", id).param("v", expectedVersion).update() == 1;
    }
}
