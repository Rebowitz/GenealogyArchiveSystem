package org.genealogyarchive.data;

import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.identity.FriendlyId;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.places.Place;
import org.genealogyarchive.places.PlaceLifecycle;
import org.genealogyarchive.places.PlaceName;
import org.genealogyarchive.places.PlaceType;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** place and place_name (V0027), place_type (V0024). Rows are never deleted. */
public final class PlaceRepository {

    public static final String OBJECT_TYPE = "place";
    public static final String PREFIX = "PL";

    /** The preferred Name; without one, the first documented Name, as a reading aid only. */
    private static final String PLACE_SELECT = """
            SELECT p.place_id, p.friendly_number, p.display_name_id,
                   coalesce(d.name_as_written, f.name_as_written) AS display_name, p.place_type, p.approximate_location,
                   p.latitude, p.longitude, p.precision_note, p.note, p.lifecycle, p.created_at,
                   coalesce(u.username, 'command line') AS created_by_label, p.row_version
              FROM gas.place p
              LEFT JOIN gas.place_name d ON d.place_name_id = p.display_name_id
              LEFT JOIN LATERAL (SELECT n.name_as_written FROM gas.place_name n
                                  WHERE n.place_id = p.place_id AND n.lifecycle = 'ACTIVE'
                                  ORDER BY n.sequence_number, n.created_at, n.place_name_id LIMIT 1) f ON true
              LEFT JOIN gas.app_user u ON u.user_id = p.created_by
            """;
    private static final RowMapper<Place> PLACE = (rs, n) -> new Place(Rows.uuid(rs, "place_id"),
            new FriendlyId(PREFIX, rs.getLong("friendly_number"), 5).value(), Rows.uuid(rs, "display_name_id"),
            rs.getString("display_name"), rs.getString("place_type"), rs.getString("approximate_location"),
            rs.getBigDecimal("latitude"), rs.getBigDecimal("longitude"), rs.getString("precision_note"), rs.getString("note"),
            PlaceLifecycle.valueOf(rs.getString("lifecycle")), Rows.instant(rs, "created_at"),
            rs.getString("created_by_label"), rs.getLong("row_version"));
    private static final String NAME_COLUMNS = """
            place_name_id, place_id, name_as_written, name_type, valid_from_date_id, valid_to_date_id, record_id, citation_id,
            note, sequence_number, lifecycle, row_version""";

    private final JdbcClient jdbc;
    private final HistoricalDateRepository dates;

    public PlaceRepository(DataSource dataSource, HistoricalDateRepository dates) {
        this.jdbc = JdbcClient.create(dataSource);
        this.dates = dates;
    }

    // ---- Places ----------------------------------------------------------------------------------

    /** The correctable values of a Place as stored, apart from its preferred Name. */
    public record PlaceFields(String typeCode, String approximateLocation, BigDecimal latitude, BigDecimal longitude,
                              String precisionNote, String note) {
    }

    public void insert(UUID id, long number, PlaceFields f, Instant at, UUID by) {
        bind(jdbc.sql("""
                INSERT INTO gas.place (place_id, friendly_number, place_type, approximate_location, latitude, longitude,
                    precision_note, note, created_at, created_by)
                VALUES (:id, :n, :type, :location, CAST(:lat AS numeric), CAST(:lon AS numeric), :precision, :note, :at, :by)
                """), f).param("id", id).param("n", number).param("at", Rows.param(at)).param("by", by).update();
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec s, PlaceFields f) {
        return s.param("type", f.typeCode()).param("location", f.approximateLocation()).param("lat", f.latitude())
                .param("lon", f.longitude()).param("precision", f.precisionNote()).param("note", f.note());
    }

    /** The preferred Name of a Place that this transaction has just created. */
    public void setFirstPreferredName(UUID placeId, UUID nameId) {
        jdbc.sql("UPDATE gas.place SET display_name_id = :n WHERE place_id = :p AND row_version = 1")
                .param("n", nameId).param("p", placeId).update();
    }

    public Optional<Place> find(UUID id) {
        return jdbc.sql(PLACE_SELECT + " WHERE p.place_id = :id").param("id", id).query(PLACE).optional();
    }

    public Optional<Place> findByNumber(long number) {
        return jdbc.sql(PLACE_SELECT + " WHERE p.friendly_number = :n").param("n", number).query(PLACE).optional();
    }

    public Map<UUID, Place> findAll(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return jdbc.sql(PLACE_SELECT + " WHERE p.place_id IN (:ids)").param("ids", List.copyOf(ids)).query(PLACE).list()
                .stream().collect(Collectors.toMap(Place::placeId, Function.identity()));
    }

    /** For a change of the Place's own row (W13). */
    public Optional<Place> lock(UUID id) {
        LockSequence.Attempt lock = LockSequence.acquire(LockSequence.Level.L2_PLACE, OBJECT_TYPE, id,
                LockSequence.Mode.UPDATE);
        Optional<Place> locked = jdbc.sql(PLACE_SELECT + " WHERE p.place_id = :id FOR UPDATE OF p")
                .param("id", id).query(PLACE).optional();
        lock.result(locked.isPresent());
        return locked;
    }

    /** For a change that depends on the Place but leaves its row as it is (W13). */
    public Optional<Place> lockShared(UUID id) {
        LockSequence.Attempt lock = LockSequence.acquire(LockSequence.Level.L2_PLACE, OBJECT_TYPE, id,
                LockSequence.Mode.SHARE);
        Optional<Place> locked = jdbc.sql(PLACE_SELECT + " WHERE p.place_id = :id FOR SHARE OF p")
                .param("id", id).query(PLACE).optional();
        lock.result(locked.isPresent());
        return locked;
    }

    /**
     * Places in alphabetical order of their shown Name, those without a Name last (D4-21). {@code name} matches anywhere in
     * any documented Name, in any case: no ranking and no similarity. {@code category} filters by the type's category.
     */
    public List<Place> list(String name, PlaceType.Category category, boolean includeDeleted, int limit) {
        return jdbc.sql("SELECT * FROM (" + PLACE_SELECT + """
                 WHERE (:deleted OR p.lifecycle = 'ACTIVE')
                   AND (CAST(:category AS text) IS NULL OR EXISTS (
                        SELECT 1 FROM gas.place_type t WHERE t.code = p.place_type AND t.category = :category))
                   AND (CAST(:name AS text) IS NULL OR EXISTS (
                        SELECT 1 FROM gas.place_name m WHERE m.place_id = p.place_id AND m.lifecycle = 'ACTIVE'
                           AND position(lower(CAST(:name AS text)) IN lower(m.name_as_written)) > 0))
                ) x ORDER BY lower(x.display_name) COLLATE "C" NULLS LAST, x.friendly_number LIMIT :n
                """).param("deleted", includeDeleted).param("category", category == null ? null : category.name())
                .param("name", name).param("n", limit).query(PLACE).list();
    }

    /** @return false if the version changed meanwhile */
    public boolean update(UUID id, long expectedVersion, UUID displayNameId, PlaceFields f) {
        return bind(jdbc.sql("""
                UPDATE gas.place SET display_name_id = :name, place_type = :type, approximate_location = :location,
                       latitude = CAST(:lat AS numeric), longitude = CAST(:lon AS numeric), precision_note = :precision,
                       note = :note, row_version = row_version + 1
                 WHERE place_id = :id AND row_version = :v
                """), f).param("name", displayNameId).param("id", id).param("v", expectedVersion).update() == 1;
    }

    /** @return false if the version changed meanwhile */
    public boolean updateLifecycle(UUID id, long expectedVersion, PlaceLifecycle to, Instant deletedAt, UUID deletedBy) {
        return jdbc.sql("""
                UPDATE gas.place SET lifecycle = :to, deleted_at = :at, deleted_by = :by, row_version = row_version + 1
                 WHERE place_id = :id AND row_version = :v
                """).param("to", to.name()).param("at", Rows.param(deletedAt)).param("by", deletedBy).param("id", id)
                .param("v", expectedVersion).update() == 1;
    }

    // ---- Names -----------------------------------------------------------------------------------

    /** The correctable values of a Name as stored. */
    public record NameFields(String nameAsWritten, String nameType, UUID validFromDateId, UUID validToDateId,
                             Provenance provenance) {
    }

    /** A Name with its stored references. For the services only: no reader gets the references unfiltered. */
    public record StoredName(PlaceName name, Provenance provenance) {
    }

    private record NameRow(UUID id, UUID placeId, NameFields f, int sequence, PlaceLifecycle lifecycle, long version) {
    }

    private static final RowMapper<NameRow> NAME = (rs, n) -> new NameRow(Rows.uuid(rs, "place_name_id"),
            Rows.uuid(rs, "place_id"), new NameFields(rs.getString("name_as_written"), rs.getString("name_type"),
            Rows.uuid(rs, "valid_from_date_id"), Rows.uuid(rs, "valid_to_date_id"),
            new Provenance(Rows.uuid(rs, "record_id"), Rows.uuid(rs, "citation_id"), rs.getString("note"))),
            rs.getInt("sequence_number"), PlaceLifecycle.valueOf(rs.getString("lifecycle")), rs.getLong("row_version"));

    /** In the order they were entered. */
    public List<StoredName> names(Collection<UUID> placeIds, boolean includeDeleted) {
        if (placeIds.isEmpty()) {
            return List.of();
        }
        return withDates(jdbc.sql("SELECT " + NAME_COLUMNS + """
                 FROM gas.place_name WHERE place_id IN (:p) AND (:all OR lifecycle = 'ACTIVE')
                 ORDER BY sequence_number, created_at, place_name_id
                """).param("p", List.copyOf(placeIds)).param("all", includeDeleted).query(NAME).list());
    }

    public Optional<StoredName> name(UUID nameId) {
        return withDates(jdbc.sql("SELECT " + NAME_COLUMNS + " FROM gas.place_name WHERE place_name_id = :id")
                .param("id", nameId).query(NAME).list()).stream().findFirst();
    }

    private List<StoredName> withDates(List<NameRow> rows) {
        Set<UUID> ids = new HashSet<>();
        for (NameRow r : rows) {
            ids.add(r.f().validFromDateId());
            ids.add(r.f().validToDateId());
        }
        ids.remove(null);
        Map<UUID, StoredHistoricalDate> stored = dates.findAll(ids);
        return rows.stream().map(r -> new StoredName(new PlaceName(r.id(), r.placeId(), r.f().nameAsWritten(), r.f().nameType(),
                PersonRepository.date(stored, r.f().validFromDateId()), PersonRepository.date(stored, r.f().validToDateId()),
                r.sequence(), r.lifecycle(), r.version()), r.f().provenance())).toList();
    }

    public int nextNameSequence(UUID placeId) {
        return jdbc.sql("SELECT coalesce(max(sequence_number), 0) + 1 FROM gas.place_name WHERE place_id = :p")
                .param("p", placeId).query(Integer.class).single();
    }

    public void insertName(UUID nameId, UUID placeId, NameFields f, int sequence, Instant at, UUID by) {
        bind(jdbc.sql("""
                INSERT INTO gas.place_name (place_name_id, place_id, name_as_written, name_type, valid_from_date_id,
                    valid_to_date_id, record_id, citation_id, note, sequence_number, created_at, created_by)
                VALUES (:id, :place, :written, :type, :from, :to, :record, :citation, :note, :seq, :at, :by)
                """), f).param("id", nameId).param("place", placeId).param("seq", sequence)
                .param("at", Rows.param(at)).param("by", by).update();
    }

    /** @return false if the version changed meanwhile */
    public boolean updateName(UUID nameId, long expectedVersion, NameFields f) {
        return bind(jdbc.sql("""
                UPDATE gas.place_name SET name_as_written = :written, name_type = :type, valid_from_date_id = :from,
                       valid_to_date_id = :to, record_id = :record, citation_id = :citation, note = :note,
                       row_version = row_version + 1
                 WHERE place_name_id = :id AND row_version = :v
                """), f).param("id", nameId).param("v", expectedVersion).update() == 1;
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec s, NameFields f) {
        return s.param("written", f.nameAsWritten()).param("type", f.nameType()).param("from", f.validFromDateId())
                .param("to", f.validToDateId()).param("record", f.provenance().recordId())
                .param("citation", f.provenance().citationId()).param("note", f.provenance().note());
    }

    /** @return false if the version changed meanwhile */
    public boolean updateNameLifecycle(UUID nameId, long expectedVersion, PlaceLifecycle to, Instant deletedAt, UUID deletedBy) {
        return jdbc.sql("""
                UPDATE gas.place_name SET lifecycle = :to, deleted_at = :at, deleted_by = :by, row_version = row_version + 1
                 WHERE place_name_id = :id AND row_version = :v
                """).param("to", to.name()).param("at", Rows.param(deletedAt)).param("by", deletedBy).param("id", nameId)
                .param("v", expectedVersion).update() == 1;
    }

    // ---- types -----------------------------------------------------------------------------------

    private static final String TYPE_COLUMNS = "code, label, category, description, retired, row_version";
    private static final RowMapper<PlaceType> TYPE = (rs, n) -> new PlaceType(rs.getString("code"), rs.getString("label"),
            PlaceType.Category.valueOf(rs.getString("category")), rs.getString("description"), rs.getBoolean("retired"),
            rs.getLong("row_version"));

    public List<PlaceType> types() {
        return jdbc.sql("SELECT " + TYPE_COLUMNS + " FROM gas.place_type ORDER BY retired, label, code").query(TYPE).list();
    }

    public Optional<PlaceType> type(String code) {
        return jdbc.sql("SELECT " + TYPE_COLUMNS + " FROM gas.place_type WHERE code = :c").param("c", code).query(TYPE).optional();
    }

    /** @return false if the code already exists */
    public boolean insertType(String code, String label, PlaceType.Category category, String description) {
        return jdbc.sql("""
                INSERT INTO gas.place_type (code, label, category, description) VALUES (:c, :l, :cat, :d)
                ON CONFLICT (code) DO NOTHING
                """).param("c", code).param("l", label).param("cat", category.name()).param("d", description).update() == 1;
    }

    /** @return false if the version changed meanwhile */
    public boolean updateType(String code, long expectedVersion, String label, String description, boolean retired) {
        return jdbc.sql("""
                UPDATE gas.place_type SET label = :l, description = :d, retired = :r, row_version = row_version + 1
                 WHERE code = :c AND row_version = :v
                """).param("l", label).param("d", description).param("r", retired).param("c", code)
                .param("v", expectedVersion).update() == 1;
    }
}
