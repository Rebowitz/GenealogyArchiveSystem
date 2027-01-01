package org.genealogyarchive.testsupport;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.people.IdentityProposal;
import org.genealogyarchive.people.PeopleServices;
import org.genealogyarchive.people.Person;
import org.genealogyarchive.people.PersonIdentityService;
import org.genealogyarchive.people.PersonName;
import org.genealogyarchive.people.PersonRelationship;
import org.genealogyarchive.people.PersonService;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.people.RelationshipService;
import org.genealogyarchive.people.RelationshipService.Details;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.RecordService.RecordInput;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Phase 4 test support over {@link RecordsFixture}. Every name and value is invented. */
public final class PeopleFixture implements AutoCloseable {

    public final RecordsFixture rx;
    public final JdbcClient sql;
    public final Actor admin;
    public final Actor editor;
    public final Actor viewer;

    private PeopleFixture(RecordsFixture rx) {
        this.rx = rx;
        this.sql = JdbcClient.create(rx.fx.ds);
        this.admin = rx.admin;
        this.editor = rx.editor;
        this.viewer = rx.viewer;
    }

    public static PeopleFixture create(Path temp) throws IOException {
        return new PeopleFixture(RecordsFixture.create(temp));
    }

    /** For tests that keep several services waiting at once. */
    public static PeopleFixture withPoolSize(Path temp, int poolSize) throws IOException {
        return new PeopleFixture(RecordsFixture.withPoolSize(temp, poolSize));
    }

    public PeopleServices people() {
        return rx.fx.services().people();
    }

    public PersonService persons() {
        return people().persons();
    }

    public RelationshipService relationships() {
        return people().relationships();
    }

    public PersonIdentityService identity() {
        return people().identity();
    }

    public HistoryService history() {
        return rx.fx.services().history();
    }

    /** A Person with one Name, or none. */
    public Person person(String name) {
        return persons().create(editor, null, null, name == null ? null : NameInput.of(name, null));
    }

    public Person again(Person p) {
        return persons().get(admin, p.personId());
    }

    public List<PersonName> names(Person p) {
        return persons().names(admin, p.personId()).stream().map(PersonService.NameView::name).toList();
    }

    public PersonRelationship relate(String type, Person a, Person b) {
        return relationships().create(editor, type, a.personId(), b.personId(), Details.NONE);
    }

    public IdentityProposal same(Person a, Person b) {
        return identity().decideSame(editor, a.personId(), b.personId(), null);
    }

    public ArchivalRecord record(Restriction restriction) {
        return rx.records().records().create(admin, new RecordInput(null, "an invented deed", null, null, null, null, null, null,
                restriction));
    }

    /** As WP5's protocol will leave it; no operation of WP2 restricts a Person. */
    public void restrict(Person p) {
        sql.sql("UPDATE gas.person SET restriction = 'RESTRICTED', row_version = row_version + 1 WHERE person_id = :p")
                .param("p", p.personId()).update();
    }

    public List<ChangeRecord> historyOf(Person p) {
        return persons().history(admin, p.personId(), history());
    }

    /**
     * What {@code action} added anywhere in the database: rows by table, and Change History entries as "history
     * object_type KIND". Only what grew or shrank is listed, so an exact comparison shows that nothing else was derived.
     */
    public Map<String, Long> added(Runnable action) {
        Map<String, Long> before = contents();
        action.run();
        Map<String, Long> delta = new TreeMap<>(contents());
        before.forEach((k, v) -> delta.merge(k, -v, Long::sum));
        delta.values().removeIf(v -> v == 0);
        return delta;
    }

    private Map<String, Long> contents() {
        Map<String, Long> out = new TreeMap<>();
        for (String table : sql.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'gas'"
                + " AND table_type = 'BASE TABLE' AND table_name <> 'change_history'").query(String.class).list()) {
            out.put(table, sql.sql("SELECT count(*) FROM gas." + table).query(Long.class).single());
        }
        sql.sql("SELECT object_type || ' ' || change_kind AS k, count(*) AS n FROM gas.change_history GROUP BY 1")
                .query((rs, n) -> Map.entry("history " + rs.getString("k"), rs.getLong("n"))).list()
                .forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }

    /** Every row of the given tables, to show that an action left them as they were. */
    public Map<String, List<String>> rows(String... tables) {
        Map<String, List<String>> out = new TreeMap<>();
        for (String t : tables) {
            out.put(t, sql.sql("SELECT x::text FROM gas." + t + " x ORDER BY 1").query(String.class).list());
        }
        return out;
    }

    public String column(String table, String idColumn, UUID id, String column) {
        return sql.sql("SELECT " + column + "::text FROM gas." + table + " WHERE " + idColumn + " = :id").param("id", id)
                .query(String.class).optional().orElse(null);
    }

    @Override
    public void close() {
        rx.close();
    }
}
