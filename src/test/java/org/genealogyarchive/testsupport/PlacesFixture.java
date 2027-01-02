package org.genealogyarchive.testsupport;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionBasis;
import org.genealogyarchive.places.JurisdictionKind;
import org.genealogyarchive.places.JurisdictionLink;
import org.genealogyarchive.places.JurisdictionService;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.places.Place;
import org.genealogyarchive.places.PlaceName;
import org.genealogyarchive.places.PlaceService;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.places.PlaceServices;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Phase 4 WP3 test support over {@link PeopleFixture}. Every name and value is invented. */
public final class PlacesFixture implements AutoCloseable {

    public final PeopleFixture people;
    public final JdbcClient sql;
    public final Actor admin;
    public final Actor editor;
    public final Actor viewer;

    private PlacesFixture(PeopleFixture people) {
        this.people = people;
        this.sql = people.sql;
        this.admin = people.admin;
        this.editor = people.editor;
        this.viewer = people.viewer;
    }

    public static PlacesFixture create(Path temp) throws IOException {
        return new PlacesFixture(PeopleFixture.create(temp));
    }

    /** For tests that keep several services waiting at once. */
    public static PlacesFixture withPoolSize(Path temp, int poolSize) throws IOException {
        return new PlacesFixture(PeopleFixture.withPoolSize(temp, poolSize));
    }

    public PlaceServices all() {
        return people.rx.fx.services().places();
    }

    public PlaceService places() {
        return all().places();
    }

    public JurisdictionService links() {
        return all().jurisdictions();
    }

    public HistoryService history() {
        return people.history();
    }

    /** A Place without a type and with one Name, or none. */
    public Place place(String name) {
        return places().create(editor, PlaceInput.NONE, name == null ? null : NameInput.of(name, null));
    }

    public Place county(String name) {
        return places().create(editor, PlaceInput.ofType("COUNTY"), NameInput.of(name, null));
    }

    public Place again(Place p) {
        return places().get(admin, p.placeId());
    }

    public List<PlaceName> names(Place p) {
        return places().names(admin, p.placeId()).stream().map(PlaceService.NameView::name).toList();
    }

    /** The references as they stand in the database, read past the services. */
    public Provenance stored(PlaceName n) {
        return stored("place_name", "place_name_id", n.placeNameId());
    }

    public Provenance stored(JurisdictionLink l) {
        return stored("jurisdiction_link", "jurisdiction_link_id", l.linkId());
    }

    private Provenance stored(String table, String key, UUID id) {
        return sql.sql("SELECT record_id, citation_id, note FROM gas." + table + " WHERE " + key + " = :id").param("id", id)
                .query((rs, n) -> new Provenance(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3))).single();
    }

    public JurisdictionLink link(Place p, Place within) {
        return links().create(editor, p.placeId(), within.placeId(), Details.of(JurisdictionKind.CIVIL));
    }

    /** A recognised civil link with dates as written; those that are a plain year are confirmed as that year. */
    public JurisdictionLink link(Place p, Place within, String from, String to) {
        JurisdictionLink l = links().create(editor, p.placeId(), within.placeId(), new Details(JurisdictionKind.CIVIL,
                JurisdictionBasis.RECOGNISED, from, to, ProvenanceInput.NONE));
        if (from != null && from.matches("\\d{4}")) {
            l = interpret(l, LinkDate.VALID_FROM, year(from));
        }
        if (to != null && to.matches("\\d{4}")) {
            l = interpret(l, LinkDate.VALID_TO, year(to));
        }
        return l;
    }

    /**
     * {@code hops} Places above each other, each within the next by two links from 1900 on, and the last within the first until
     * {@code back}. There are 2 to the power of {@code hops} ways from the first back to it.
     */
    public Place manyWays(String name, int hops, String back) {
        Place first = place(name + " 0");
        Place at = first;
        for (int i = 1; i <= hops; i++) {
            Place next = place(name + " " + i);
            link(at, next, "1900", null);
            link(at, next, "1900", null);
            at = next;
        }
        link(at, first, null, back);
        return first;
    }

    public static DateInterpretation year(String year) {
        return DateInterpretation.of(DateForm.POINT, DatePoint.year(Integer.parseInt(year)));
    }

    public JurisdictionLink interpret(JurisdictionLink l, LinkDate which, DateInterpretation reading) {
        return links().interpretDate(editor, l.linkId(), l.version(), which, reading, InterpretationOrigin.RESEARCHER);
    }

    /** The links of a Place to what it lies within, in the order they are shown. */
    public List<JurisdictionLink> within(Place p) {
        return links().ofPlace(admin, p.placeId()).within().stream().map(JurisdictionService.LinkView::link).toList();
    }

    public List<ChangeRecord> historyOf(Place p) {
        return places().history(admin, p.placeId(), history());
    }

    @Override
    public void close() {
        people.close();
    }
}
