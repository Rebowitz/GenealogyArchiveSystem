package org.genealogyarchive.data;

import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.people.PersonRelationship;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.people.RelationshipLifecycle;
import org.genealogyarchive.people.RelationshipType;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** person_relationship (V0026), relationship_type and parentage_qualifier (V0024). Rows are never deleted. */
public final class PersonRelationshipRepository {

    public static final String OBJECT_TYPE = "person_relationship";

    private static final String COLUMNS = """
            relationship_id, relationship_type, person_a_id, person_b_id, parentage_qualifier, period_start_date_id,
            period_end_date_id, record_id, citation_id, note, lifecycle, created_at, row_version""";

    /** The correctable values of a relationship as stored. */
    public record RelationshipFields(String parentageQualifier, UUID startDateId, UUID endDateId, Provenance provenance) {
    }

    private record Row(UUID id, String type, UUID a, UUID b, RelationshipFields f, RelationshipLifecycle lifecycle,
                       Instant createdAt, long version) {
    }

    private static final RowMapper<Row> ROW = (rs, n) -> new Row(Rows.uuid(rs, "relationship_id"),
            rs.getString("relationship_type"), Rows.uuid(rs, "person_a_id"), Rows.uuid(rs, "person_b_id"),
            new RelationshipFields(rs.getString("parentage_qualifier"), Rows.uuid(rs, "period_start_date_id"),
                    Rows.uuid(rs, "period_end_date_id"),
                    new Provenance(Rows.uuid(rs, "record_id"), Rows.uuid(rs, "citation_id"), rs.getString("note"))),
            RelationshipLifecycle.valueOf(rs.getString("lifecycle")), Rows.instant(rs, "created_at"), rs.getLong("row_version"));

    private final JdbcClient jdbc;
    private final HistoricalDateRepository dates;

    public PersonRelationshipRepository(DataSource dataSource, HistoricalDateRepository dates) {
        this.jdbc = JdbcClient.create(dataSource);
        this.dates = dates;
    }

    private List<PersonRelationship> withDates(List<Row> rows) {
        Set<UUID> ids = new HashSet<>();
        for (Row r : rows) {
            ids.add(r.f().startDateId());
            ids.add(r.f().endDateId());
        }
        ids.remove(null);
        Map<UUID, StoredHistoricalDate> stored = dates.findAll(ids);
        return rows.stream().map(r -> new PersonRelationship(r.id(), r.type(), r.a(), r.b(), r.f().parentageQualifier(),
                PersonRepository.date(stored, r.f().startDateId()), PersonRepository.date(stored, r.f().endDateId()),
                r.f().provenance(), r.lifecycle(), r.createdAt(), r.version())).toList();
    }

    public Optional<PersonRelationship> find(UUID id) {
        return withDates(jdbc.sql("SELECT " + COLUMNS + " FROM gas.person_relationship WHERE relationship_id = :id")
                .param("id", id).query(ROW).list()).stream().findFirst();
    }

    /** All of a Person's relationships, withdrawn ones included, in the order they were entered. */
    public List<PersonRelationship> ofPerson(UUID personId) {
        return withDates(jdbc.sql("SELECT " + COLUMNS + """
                 FROM gas.person_relationship WHERE person_a_id = :p OR person_b_id = :p ORDER BY created_at, relationship_id
                """).param("p", personId).query(ROW).list());
    }

    public void insert(UUID id, String type, UUID personA, UUID personB, RelationshipFields f, Instant at, UUID by) {
        bind(jdbc.sql("""
                INSERT INTO gas.person_relationship (relationship_id, relationship_type, person_a_id, person_b_id, parentage_qualifier,
                    period_start_date_id, period_end_date_id, record_id, citation_id, note, created_at, created_by)
                VALUES (:id, :type, :a, :b, :qualifier, :start, :end, :record, :citation, :note, :at, :by)
                """), f).param("id", id).param("type", type).param("a", personA).param("b", personB)
                .param("at", Rows.param(at)).param("by", by).update();
    }

    /** @return false if the version changed meanwhile */
    public boolean update(UUID id, long expectedVersion, RelationshipFields f) {
        return bind(jdbc.sql("""
                UPDATE gas.person_relationship SET parentage_qualifier = :qualifier, period_start_date_id = :start,
                       period_end_date_id = :end, record_id = :record, citation_id = :citation, note = :note,
                       row_version = row_version + 1
                 WHERE relationship_id = :id AND row_version = :v
                """), f).param("id", id).param("v", expectedVersion).update() == 1;
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec s, RelationshipFields f) {
        return s.param("qualifier", f.parentageQualifier()).param("start", f.startDateId()).param("end", f.endDateId())
                .param("record", f.provenance().recordId()).param("citation", f.provenance().citationId())
                .param("note", f.provenance().note());
    }

    /** @return false if the version changed meanwhile */
    public boolean withdraw(UUID id, long expectedVersion, Instant at, UUID by) {
        return jdbc.sql("""
                UPDATE gas.person_relationship SET lifecycle = 'WITHDRAWN', withdrawn_at = :at, withdrawn_by = :by,
                       row_version = row_version + 1
                 WHERE relationship_id = :id AND row_version = :v AND lifecycle = 'ACTIVE'
                """).param("at", Rows.param(at)).param("by", by).param("id", id).param("v", expectedVersion).update() == 1;
    }

    // ---- vocabularies ----------------------------------------------------------------------------

    private static final String TYPE_COLUMNS = "code, label, inverse_label, directed, category, description, retired, row_version";
    private static final RowMapper<RelationshipType> TYPE = (rs, n) -> new RelationshipType(rs.getString("code"),
            rs.getString("label"), rs.getString("inverse_label"), rs.getBoolean("directed"),
            RelationshipType.Category.valueOf(rs.getString("category")), rs.getString("description"),
            rs.getBoolean("retired"), rs.getLong("row_version"));

    public List<RelationshipType> types() {
        return jdbc.sql("SELECT " + TYPE_COLUMNS + " FROM gas.relationship_type ORDER BY retired, label, code").query(TYPE).list();
    }

    public Optional<RelationshipType> type(String code) {
        return jdbc.sql("SELECT " + TYPE_COLUMNS + " FROM gas.relationship_type WHERE code = :c").param("c", code)
                .query(TYPE).optional();
    }

    /** @return false if the code already exists */
    public boolean insertType(RelationshipType t) {
        return jdbc.sql("""
                INSERT INTO gas.relationship_type (code, label, inverse_label, directed, category, description)
                VALUES (:c, :l, :i, :d, :cat, :desc) ON CONFLICT (code) DO NOTHING
                """).param("c", t.code()).param("l", t.label()).param("i", t.inverseLabel()).param("d", t.directed())
                .param("cat", t.category().name()).param("desc", t.description()).update() == 1;
    }

    /** @return false if the version changed meanwhile */
    public boolean updateType(String code, long expectedVersion, String label, String inverseLabel, String description,
                              boolean retired) {
        return jdbc.sql("""
                UPDATE gas.relationship_type SET label = :l, inverse_label = :i, description = :desc, retired = :r,
                       row_version = row_version + 1
                 WHERE code = :c AND row_version = :v
                """).param("l", label).param("i", inverseLabel).param("desc", description).param("r", retired)
                .param("c", code).param("v", expectedVersion).update() == 1;
    }

    /** A parentage qualifier; the values are fixed by the specification. */
    public record Qualifier(String code, String label) {
    }

    /** UNSPECIFIED first. */
    public List<Qualifier> qualifiers() {
        return jdbc.sql("SELECT code, label FROM gas.parentage_qualifier ORDER BY code <> 'UNSPECIFIED', label, code")
                .query((rs, n) -> new Qualifier(rs.getString("code"), rs.getString("label"))).list();
    }
}
