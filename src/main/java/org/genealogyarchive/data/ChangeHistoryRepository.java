package org.genealogyarchive.data;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** change_history rows (V0004). Append-only. */
public final class ChangeHistoryRepository {

    private static final String SELECT = """
            SELECT h.change_id, h.occurred_at, h.actor_kind, h.actor_user_id, h.actor_label,
                   h.object_type, h.object_id, h.change_kind, h.reason,
                   f.ord, f.item ->> 'field' AS field, f.item ->> 'class' AS field_class,
                   f.item ->> 'before' AS before_value, f.item ->> 'after' AS after_value
              FROM gas.change_history h
              LEFT JOIN LATERAL jsonb_array_elements(h.field_changes) WITH ORDINALITY AS f(item, ord) ON true
            """;

    private final JdbcClient jdbc;

    public ChangeHistoryRepository(DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
    }

    public void insert(ChangeRecord record, String fieldChangesJson) {
        jdbc.sql("""
                INSERT INTO gas.change_history (change_id, occurred_at, actor_kind, actor_user_id, actor_label,
                                                object_type, object_id, change_kind, field_changes, reason)
                VALUES (:id, :at, :kind, :userId, :label, :type, :objectId, :changeKind, CAST(:fields AS jsonb), :reason)
                """)
                .param("id", record.changeId()).param("at", Rows.param(record.occurredAt()))
                .param("kind", record.actorKind().name()).param("userId", record.actorUserId())
                .param("label", record.actorLabel()).param("type", record.objectType())
                .param("objectId", record.objectId()).param("changeKind", record.changeKind())
                .param("fields", fieldChangesJson).param("reason", record.reason())
                .update();
    }

    public List<ChangeRecord> forObject(String objectType, UUID objectId) {
        return group(jdbc.sql(SELECT + " WHERE h.object_type = :type AND h.object_id = :id ORDER BY h.occurred_at, h.change_id, f.ord")
                .param("type", objectType).param("id", objectId)
                .query((rs, n) -> row(rs)).list());
    }

    public List<ChangeRecord> recent(int limit) {
        return recent(limit, false);
    }

    /**
     * The most recent entries. With {@code excludeRestrictedFiles}, entries about Archival Files that are
     * restricted now (and, since Phase 3, restricted Archival Records and Citations of them) are left out before
     * the limit is applied, so a reader without access to restricted
     * Files still gets a full page and learns nothing from gaps (Phase 2, P2-H/B2, GAS-P2-003).
     */
    public List<ChangeRecord> recent(int limit, boolean excludeRestrictedFiles) {
        List<ChangeRecord> found = recent(limit, excludeRestrictedFiles, "");
        // Phase 4 (D4-15): the same for restricted Persons. Without an entry about Persons there is none to leave out.
        return excludeRestrictedFiles && found.stream().anyMatch(r -> PEOPLE_TYPES.contains(r.objectType()))
                ? recent(limit, true, " AND NOT c.object_id IN (" + RESTRICTED_PEOPLE_OBJECTS + ")") : found;
    }

    /** Objects whose entries are about Persons (V0026). */
    public static final java.util.Set<String> PEOPLE_TYPES = java.util.Set.of("person", "person_relationship", "person_identity_proposal");

    private static final String RESTRICTED_PEOPLE_OBJECTS = """
            SELECT p.person_id FROM gas.person p WHERE p.restriction = 'RESTRICTED'
            UNION ALL SELECT r.relationship_id FROM gas.person_relationship r JOIN gas.person p
                ON p.person_id IN (r.person_a_id, r.person_b_id) AND p.restriction = 'RESTRICTED'
            UNION ALL SELECT i.proposal_id FROM gas.person_identity_proposal i JOIN gas.person p
                ON p.person_id IN (i.person_low_id, i.person_high_id) AND 'RESTRICTED' IN (p.restriction, i.restriction)""";

    /** Of the given ids: restricted Persons and identity proposals, and relationships and proposals that name a restricted Person. */
    public java.util.Set<UUID> restrictedPeopleObjects(java.util.Collection<UUID> ids) {
        return ids.isEmpty() ? java.util.Set.of() : new java.util.HashSet<>(jdbc.sql("SELECT x.person_id FROM ("
                + RESTRICTED_PEOPLE_OBJECTS + ") x WHERE x.person_id IN (:ids)").param("ids", List.copyOf(ids))
                .query((rs, n) -> Rows.uuid(rs, "person_id")).list());
    }

    private List<ChangeRecord> recent(int limit, boolean excludeRestrictedFiles, String andAlso) {
        // Phase 3 (D3-04): entries about restricted Archival Records and Citations of them are left out the same way.
        String filter = excludeRestrictedFiles ? """
                 WHERE NOT (c.object_type = 'archival_file' AND EXISTS (
                       SELECT 1 FROM gas.archival_file a WHERE a.file_id = c.object_id AND a.restriction = 'RESTRICTED'))
                   AND NOT (c.object_type = 'archival_record' AND EXISTS (
                       SELECT 1 FROM gas.archival_record r WHERE r.record_id = c.object_id AND r.restriction = 'RESTRICTED'))
                   AND NOT (c.object_type = 'citation' AND EXISTS (
                       SELECT 1 FROM gas.citation t JOIN gas.archival_record r ON r.record_id = t.record_id
                        WHERE t.citation_id = c.object_id AND r.restriction = 'RESTRICTED'))
                """ : "";
        return group(jdbc.sql(SELECT + """
                 WHERE h.change_id IN (SELECT c.change_id FROM gas.change_history c
                """ + filter + andAlso + """
                  ORDER BY c.occurred_at DESC, c.change_id DESC LIMIT :limit)
                 ORDER BY h.occurred_at DESC, h.change_id DESC, f.ord
                """).param("limit", limit).query((rs, n) -> row(rs)).list());
    }

    /**
     * Of the given ids, those of objects other than Archival Files that have Change History (archive,
     * volumes, users): identifiers a reader legitimately sees in history values (GAS-P2-FV02).
     */
    public java.util.Set<UUID> historyObjectsOtherThan(String objectType, java.util.Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return java.util.Set.of();
        }
        return new java.util.HashSet<>(jdbc.sql("""
                SELECT DISTINCT object_id FROM gas.change_history WHERE object_type <> :type AND object_id IN (:ids)
                """).param("type", objectType).param("ids", List.copyOf(ids))
                .query((rs, n) -> Rows.uuid(rs, "object_id")).list());
    }

    public long count() {
        return jdbc.sql("SELECT count(*) FROM gas.change_history").query(Long.class).single();
    }

    private record Row(ChangeRecord header, FieldChange field) {
    }

    private static Row row(java.sql.ResultSet rs) throws java.sql.SQLException {
        String userId = rs.getString("actor_user_id");
        ChangeRecord header = new ChangeRecord(Rows.uuid(rs, "change_id"), Rows.instant(rs, "occurred_at"),
                Actor.Kind.valueOf(rs.getString("actor_kind")), userId == null ? null : UUID.fromString(userId),
                rs.getString("actor_label"), rs.getString("object_type"), Rows.uuid(rs, "object_id"),
                rs.getString("change_kind"), List.of(), rs.getString("reason"));
        String field = rs.getString("field");
        FieldChange change = field == null ? null : new FieldChange(field, FieldClass.valueOf(rs.getString("field_class")),
                rs.getString("before_value"), rs.getString("after_value"));
        return new Row(header, change);
    }

    private static List<ChangeRecord> group(List<Row> rows) {
        Map<UUID, ChangeRecord> headers = new LinkedHashMap<>();
        Map<UUID, List<FieldChange>> fields = new LinkedHashMap<>();
        for (Row r : rows) {
            headers.putIfAbsent(r.header().changeId(), r.header());
            List<FieldChange> list = fields.computeIfAbsent(r.header().changeId(), k -> new ArrayList<>());
            if (r.field() != null) {
                list.add(r.field());
            }
        }
        List<ChangeRecord> result = new ArrayList<>();
        headers.forEach((id, h) -> result.add(new ChangeRecord(h.changeId(), h.occurredAt(), h.actorKind(),
                h.actorUserId(), h.actorLabel(), h.objectType(), h.objectId(), h.changeKind(), fields.get(id), h.reason())));
        return result;
    }
}
