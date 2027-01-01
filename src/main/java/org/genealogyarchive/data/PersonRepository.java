package org.genealogyarchive.data;

import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.identity.FriendlyId;
import org.genealogyarchive.people.LivingStatus;
import org.genealogyarchive.people.Person;
import org.genealogyarchive.people.PersonLifecycle;
import org.genealogyarchive.people.PersonName;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.preservation.Restriction;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** person and person_name (V0026). Rows are never deleted. */
public final class PersonRepository {

    public static final String OBJECT_TYPE = "person";
    public static final String PREFIX = "P";

    /** The preferred Name; without one, the first documented Name, as a reading aid only. */
    private static final String PERSON_SELECT = """
            SELECT p.person_id, p.friendly_number, p.display_name_id,
                   coalesce(d.name_as_written, f.name_as_written) AS display_name, p.living_status, p.note, p.restriction,
                   p.lifecycle, p.created_at, coalesce(u.username, 'command line') AS created_by_label, p.row_version
              FROM gas.person p
              LEFT JOIN gas.person_name d ON d.person_name_id = p.display_name_id
              LEFT JOIN LATERAL (SELECT n.name_as_written FROM gas.person_name n
                                  WHERE n.person_id = p.person_id AND n.lifecycle = 'ACTIVE'
                                  ORDER BY n.sequence_number, n.created_at, n.person_name_id LIMIT 1) f ON true
              LEFT JOIN gas.app_user u ON u.user_id = p.created_by
            """;
    private static final RowMapper<Person> PERSON = (rs, n) -> new Person(Rows.uuid(rs, "person_id"),
            new FriendlyId(PREFIX, rs.getLong("friendly_number"), 5).value(), Rows.uuid(rs, "display_name_id"),
            rs.getString("display_name"), LivingStatus.valueOf(rs.getString("living_status")), rs.getString("note"),
            Restriction.valueOf(rs.getString("restriction")), PersonLifecycle.valueOf(rs.getString("lifecycle")),
            Rows.instant(rs, "created_at"), rs.getString("created_by_label"), rs.getLong("row_version"));
    private static final String NAME_COLUMNS = """
            person_name_id, person_id, name_as_written, given, surname, prefix, suffix, name_type, valid_from_date_id,
            valid_to_date_id, record_id, citation_id, note, sequence_number, lifecycle, row_version""";

    private final JdbcClient jdbc;
    private final HistoricalDateRepository dates;

    public PersonRepository(DataSource dataSource, HistoricalDateRepository dates) {
        this.jdbc = JdbcClient.create(dataSource);
        this.dates = dates;
    }

    // ---- Persons ---------------------------------------------------------------------------------

    public void insert(UUID id, long number, LivingStatus living, String note, Instant at, UUID by) {
        jdbc.sql("""
                INSERT INTO gas.person (person_id, friendly_number, living_status, note, created_at, created_by)
                VALUES (:id, :n, :living, :note, :at, :by)
                """).param("id", id).param("n", number).param("living", living.name()).param("note", note)
                .param("at", Rows.param(at)).param("by", by).update();
    }

    /** The preferred Name of a Person that this transaction has just created. */
    public void setFirstPreferredName(UUID personId, UUID nameId) {
        jdbc.sql("UPDATE gas.person SET display_name_id = :n WHERE person_id = :p AND row_version = 1")
                .param("n", nameId).param("p", personId).update();
    }

    public Optional<Person> find(UUID id) {
        return jdbc.sql(PERSON_SELECT + " WHERE p.person_id = :id").param("id", id).query(PERSON).optional();
    }

    public Optional<Person> findByNumber(long number) {
        return jdbc.sql(PERSON_SELECT + " WHERE p.friendly_number = :n").param("n", number).query(PERSON).optional();
    }

    public Map<UUID, Person> findAll(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return jdbc.sql(PERSON_SELECT + " WHERE p.person_id IN (:ids)").param("ids", List.copyOf(ids)).query(PERSON).list()
                .stream().collect(Collectors.toMap(Person::personId, Function.identity()));
    }

    /** For a change of the Person's own row. */
    public Optional<Person> lock(UUID id) {
        LockSequence.Attempt lock = LockSequence.acquire(LockSequence.Level.L2_PERSON, OBJECT_TYPE, id,
                LockSequence.Mode.UPDATE);
        Optional<Person> locked = jdbc.sql(PERSON_SELECT + " WHERE p.person_id = :id FOR UPDATE OF p")
                .param("id", id).query(PERSON).optional();
        lock.result(locked.isPresent());
        return locked;
    }

    /** For a change that depends on the Person but leaves its row as it is. */
    public Optional<Person> lockShared(UUID id) {
        LockSequence.Attempt lock = LockSequence.acquire(LockSequence.Level.L2_PERSON, OBJECT_TYPE, id,
                LockSequence.Mode.SHARE);
        Optional<Person> locked = jdbc.sql(PERSON_SELECT + " WHERE p.person_id = :id FOR SHARE OF p")
                .param("id", id).query(PERSON).optional();
        lock.result(locked.isPresent());
        return locked;
    }

    /**
     * Persons in alphabetical order of their shown Name, those without a Name last (D4-21). {@code name} matches anywhere in
     * any documented Name, in any case: no ranking and no similarity. Restricted Persons are left out before the limit.
     */
    public List<Person> list(String name, boolean includeDeleted, boolean includeRestricted, int limit) {
        return jdbc.sql("SELECT * FROM (" + PERSON_SELECT + """
                 WHERE (:deleted OR p.lifecycle = 'ACTIVE') AND (:restricted OR p.restriction = 'NORMAL')
                   AND (CAST(:name AS text) IS NULL OR EXISTS (
                        SELECT 1 FROM gas.person_name m WHERE m.person_id = p.person_id AND m.lifecycle = 'ACTIVE'
                           AND (position(lower(CAST(:name AS text)) IN lower(m.name_as_written)) > 0
                                OR position(lower(CAST(:name AS text))
                                            IN lower(concat_ws(' ', m.prefix, m.given, m.surname, m.suffix))) > 0)))
                ) x ORDER BY lower(x.display_name) COLLATE "C" NULLS LAST, x.friendly_number LIMIT :n
                """).param("deleted", includeDeleted).param("restricted", includeRestricted).param("name", name)
                .param("n", limit).query(PERSON).list();
    }

    /** @return false if the version changed meanwhile */
    public boolean update(UUID id, long expectedVersion, UUID displayNameId, LivingStatus living, String note) {
        return jdbc.sql("""
                UPDATE gas.person SET display_name_id = :name, living_status = :living, note = :note, row_version = row_version + 1
                 WHERE person_id = :id AND row_version = :v
                """).param("name", displayNameId).param("living", living.name()).param("note", note).param("id", id)
                .param("v", expectedVersion).update() == 1;
    }

    /** @return false if the version changed meanwhile */
    public boolean updateLifecycle(UUID id, long expectedVersion, PersonLifecycle to, Instant deletedAt, UUID deletedBy) {
        return jdbc.sql("""
                UPDATE gas.person SET lifecycle = :to, deleted_at = :at, deleted_by = :by, row_version = row_version + 1
                 WHERE person_id = :id AND row_version = :v
                """).param("to", to.name()).param("at", Rows.param(deletedAt)).param("by", deletedBy).param("id", id)
                .param("v", expectedVersion).update() == 1;
    }

    // ---- Names -----------------------------------------------------------------------------------

    /** The correctable values of a Name as stored. */
    public record NameFields(String nameAsWritten, String given, String surname, String prefix, String suffix,
                             String nameType, UUID validFromDateId, UUID validToDateId, Provenance provenance) {
    }

    private record NameRow(UUID id, UUID personId, NameFields f, int sequence, PersonLifecycle lifecycle, long version) {
    }

    private static final RowMapper<NameRow> NAME = (rs, n) -> new NameRow(Rows.uuid(rs, "person_name_id"),
            Rows.uuid(rs, "person_id"), new NameFields(rs.getString("name_as_written"), rs.getString("given"),
            rs.getString("surname"), rs.getString("prefix"), rs.getString("suffix"), rs.getString("name_type"),
            Rows.uuid(rs, "valid_from_date_id"), Rows.uuid(rs, "valid_to_date_id"),
            new Provenance(Rows.uuid(rs, "record_id"), Rows.uuid(rs, "citation_id"), rs.getString("note"))),
            rs.getInt("sequence_number"), PersonLifecycle.valueOf(rs.getString("lifecycle")), rs.getLong("row_version"));

    /** In the order they were entered. */
    public List<PersonName> names(Collection<UUID> personIds, boolean includeDeleted) {
        if (personIds.isEmpty()) {
            return List.of();
        }
        return withDates(jdbc.sql("SELECT " + NAME_COLUMNS + """
                 FROM gas.person_name WHERE person_id IN (:p) AND (:all OR lifecycle = 'ACTIVE')
                 ORDER BY sequence_number, created_at, person_name_id
                """).param("p", List.copyOf(personIds)).param("all", includeDeleted).query(NAME).list());
    }

    public Optional<PersonName> name(UUID nameId) {
        return withDates(jdbc.sql("SELECT " + NAME_COLUMNS + " FROM gas.person_name WHERE person_name_id = :id")
                .param("id", nameId).query(NAME).list()).stream().findFirst();
    }

    private List<PersonName> withDates(List<NameRow> rows) {
        Set<UUID> ids = rows.stream().flatMap(r -> Stream.of(Optional.ofNullable(r.f().validFromDateId()),
                Optional.ofNullable(r.f().validToDateId()))).flatMap(Optional::stream).collect(Collectors.toCollection(HashSet::new));
        Map<UUID, StoredHistoricalDate> stored = dates.findAll(ids);
        return rows.stream().map(r -> new PersonName(r.id(), r.personId(), r.f().nameAsWritten(), r.f().given(),
                r.f().surname(), r.f().prefix(), r.f().suffix(), r.f().nameType(), date(stored, r.f().validFromDateId()),
                date(stored, r.f().validToDateId()), r.f().provenance(), r.sequence(), r.lifecycle(), r.version())).toList();
    }

    static StoredHistoricalDate date(Map<UUID, StoredHistoricalDate> stored, UUID id) {
        return id == null ? null : Objects.requireNonNull(stored.get(id), "A date is missing");
    }

    public int nextNameSequence(UUID personId) {
        return jdbc.sql("SELECT coalesce(max(sequence_number), 0) + 1 FROM gas.person_name WHERE person_id = :p")
                .param("p", personId).query(Integer.class).single();
    }

    public void insertName(UUID nameId, UUID personId, NameFields f, int sequence, Instant at, UUID by) {
        bind(jdbc.sql("""
                INSERT INTO gas.person_name (person_name_id, person_id, name_as_written, given, surname, prefix, suffix, name_type,
                    valid_from_date_id, valid_to_date_id, record_id, citation_id, note, sequence_number, created_at, created_by)
                VALUES (:id, :person, :written, :given, :surname, :prefix, :suffix, :type, :from, :to, :record, :citation,
                    :note, :seq, :at, :by)
                """), f).param("id", nameId).param("person", personId).param("seq", sequence)
                .param("at", Rows.param(at)).param("by", by).update();
    }

    /** @return false if the version changed meanwhile */
    public boolean updateName(UUID nameId, long expectedVersion, NameFields f) {
        return bind(jdbc.sql("""
                UPDATE gas.person_name SET name_as_written = :written, given = :given, surname = :surname, prefix = :prefix,
                       suffix = :suffix, name_type = :type, valid_from_date_id = :from, valid_to_date_id = :to,
                       record_id = :record, citation_id = :citation, note = :note, row_version = row_version + 1
                 WHERE person_name_id = :id AND row_version = :v
                """), f).param("id", nameId).param("v", expectedVersion).update() == 1;
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec s, NameFields f) {
        return s.param("written", f.nameAsWritten()).param("given", f.given()).param("surname", f.surname())
                .param("prefix", f.prefix()).param("suffix", f.suffix()).param("type", f.nameType())
                .param("from", f.validFromDateId()).param("to", f.validToDateId())
                .param("record", f.provenance().recordId()).param("citation", f.provenance().citationId())
                .param("note", f.provenance().note());
    }

    /** @return false if the version changed meanwhile */
    public boolean updateNameLifecycle(UUID nameId, long expectedVersion, PersonLifecycle to, Instant deletedAt, UUID deletedBy) {
        return jdbc.sql("""
                UPDATE gas.person_name SET lifecycle = :to, deleted_at = :at, deleted_by = :by, row_version = row_version + 1
                 WHERE person_name_id = :id AND row_version = :v
                """).param("to", to.name()).param("at", Rows.param(deletedAt)).param("by", deletedBy).param("id", nameId)
                .param("v", expectedVersion).update() == 1;
    }
}
