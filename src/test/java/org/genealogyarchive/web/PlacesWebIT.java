package org.genealogyarchive.web;

import org.genealogyarchive.boot.ProcessLauncher;
import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.people.Provenance;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionBasis;
import org.genealogyarchive.places.JurisdictionKind;
import org.genealogyarchive.places.JurisdictionLink;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.Place;
import org.genealogyarchive.places.PlaceName;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.preservation.Restriction;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.Citation;
import org.genealogyarchive.testsupport.ArchiveFixtures;
import org.genealogyarchive.testsupport.PlacesFixture;
import org.genealogyarchive.testsupport.TestDatabase;
import org.genealogyarchive.testsupport.WebSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** The Places pages through the real web process (plan s.7, items 4, 7 and 8; UI-001, UI-003; SEC-002, SEC-003, SEC-007). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PlacesWebIT {

    PlacesFixture f;
    ConfigurableApplicationContext app;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PlacesFixture.create(temp);
        var fx = f.people.rx.fx;
        InstallationConfig base = TestDatabase.installationConfig(fx.db.settings());
        app = ProcessLauncher.startWeb(new InstallationConfig(base.sourceFile(), base.database(), base.server(), base.logging(),
                Map.of(fx.volumeId, fx.volumeRoot), new FileSettings(Optional.of(fx.staging), Optional.of(fx.cache),
                FileSettings.DEFAULT_MAX_UPLOAD_BYTES, Duration.ofMinutes(15))), Map.of());
    }

    @AfterAll
    void tearDown() {
        if (app != null) {
            app.close();
        }
        f.close();
    }

    private WebSession signedIn(String user) {
        WebSession s = new WebSession(app);
        assertThat(WebSession.location(s.signIn(user, ArchiveFixtures.PASSWORD))).doesNotContain("error");
        return s;
    }

    private static String page(WebSession s, String path) {
        HttpResponse<String> r = s.get(path);
        assertThat(r.statusCode()).as(path + "\n" + r.body()).isEqualTo(200);
        return r.body();
    }

    private static void saved(HttpResponse<String> r) {
        assertThat(r.statusCode()).as(r.body()).isEqualTo(302);
    }

    private static UUID created(HttpResponse<String> r) {
        saved(r);
        Matcher m = Pattern.compile("/places/([0-9a-f-]{36})").matcher(WebSession.location(r));
        assertThat(m.find()).as(WebSession.location(r)).isTrue();
        return UUID.fromString(m.group(1));
    }

    /** A page's text without its markup. */
    private static String text(String html) {
        return html.replaceAll("(?s)<[^>]*>", " ").replaceAll("\\s+", " ");
    }

    private static String at(Place p) {
        return "/places/" + p.placeId();
    }

    @Test
    void findByAnyDocumentedNameByIdAndByGroup() {
        Place p = f.county("Hepzibah County");
        f.places().addName(f.editor, p.placeId(), NameInput.of("Vandersample Parish", "HISTORICAL"));
        f.link(p, f.place("Findable State"));
        WebSession viewer = signedIn("viewer1");
        assertThat(text(page(viewer, "/places?name=VANDERSAM"))).contains(p.friendlyId(), "Hepzibah County", "Vandersample Parish", "County", "Findable State");
        assertThat(page(viewer, "/places?name=vandersam&category=JURISDICTIONAL")).contains(at(p));
        assertThat(page(viewer, "/places?name=vandersam&category=LOCALITY")).contains("No Places.");
        assertThat(page(viewer, "/places?name=nowherehasthis&category=")).contains("No Places.");
        assertThat(WebSession.location(viewer.get("/places/find?id=" + p.friendlyId().toLowerCase()))).endsWith(at(p));
        assertThat(viewer.get("/places/find?id=PL99999").statusCode()).isEqualTo(404);
        assertThat(page(viewer, "/people")).as("the navigation").contains("href=\"/places\"");
    }

    /** UI-003, A-003: an empty form makes a Place. */
    @Test
    void ui003_aMinimalPlaceNeedsNothing() {
        WebSession editor = signedIn("editor1");
        UUID id = created(editor.submit("/places", "/places", Map.of()));
        assertThat(text(page(editor, "/places/" + id))).contains("(name not known)", "No Name is known.", "None recorded.", "Nothing else recorded.")
                .doesNotContain("For attention");
        assertThat(f.places().get(f.viewer, id).typeCode()).isNull();
    }

    /** A researcher's whole work on one Place: Names, a change of county, corrections, deletion and restoration. */
    @Test
    void namesAndJurisdictionsInTheBrowser() {
        WebSession editor = signedIn("editor1");
        Place before = f.county("Webold County");
        Place after = f.county("Webnew County");
        UUID id = created(editor.submit("/places", "/places", Map.of("nameAsWritten", "Webmill", "nameType", "HISTORICAL", "validFrom", "abt 1790",
                "nameNote", "a plat", "approximateLocation", "on the run,\nbelow the ford", "latitude", "39.10", "longitude", "-78.2", "precisionNote", "within a mile",
                "note", "a mill seat")));
        String at = "/places/" + id;
        assertThat(text(page(editor, at))).contains("Webmill", "Historical", "from abt 1790", "a plat", "39.10, -78.2", "(within a mile)", "a mill seat", "below the ford");
        saved(editor.submit(at, at + "/names", Map.of("nameAsWritten", "Webmill Town", "nameType", "CURRENT")));
        List<PlaceName> names = f.names(f.places().get(f.admin, id));
        saved(editor.submit(at, at + "/names/" + names.get(1).placeNameId() + "/prefer", Map.of("version", version(id))));
        assertThat(page(editor, at)).contains("<h1>Webmill Town</h1>");

        // The other Place is looked up by Name, and what it lies within tells namesakes apart.
        assertThat(text(page(editor, at + "?find=webold"))).contains(before.friendlyId() + " Webold County", "County");
        assertThat(text(page(editor, at + "?find=nothinglikeit"))).contains("No other Place has that in a documented Name.");
        saved(editor.submit(at, at + "/jurisdictions", Map.of("other", after.friendlyId(), "kind", "CIVIL", "basis", "RECOGNISED", "validFrom", "1838")));
        saved(editor.submit(at, at + "/jurisdictions", Map.of("other", before.friendlyId(), "kind", "CIVIL", "basis", "UNKNOWN", "validTo", "1838", "note", "tax list")));
        JurisdictionLink old = f.within(f.places().get(f.admin, id)).stream().filter(l -> l.jurisdictionPlaceId().equals(before.placeId())).findFirst().orElseThrow();
        assertThat(text(page(editor, at))).contains("Webnew County civil , recognised from 1838", "until 1838", "tax list");
        assertThat(text(page(editor, at(before)))).contains("Places that lay within it", "Webmill Town").as("provenance stands at the lower Place").doesNotContain("tax list");

        String link = at + "/jurisdictions/" + old.linkId();
        saved(editor.submit(at, link, Map.of("version", "1", "kind", "CIVIL", "basis", "DISPUTED", "validTo", "1838", "note", "two tax lists")));
        assertThat(editor.submit(at, link, Map.of("version", "1", "kind", "CIVIL")).statusCode()).as("stale").isEqualTo(409);
        assertThat(editor.submit(at(before), at(before) + "/jurisdictions/" + old.linkId() + "/withdraw", Map.of("version", "2")).statusCode())
                .as("not reached through the other Place").isEqualTo(404);
        saved(editor.submit(at, link + "/withdraw", Map.of("version", "2", "reason", "another mill")));
        assertThat(text(page(editor, at))).contains("(withdrawn)", "another mill", "disputed");

        PlaceName n = names.get(0);
        saved(editor.submit(at, at + "/names/" + n.placeNameId(), Map.of("version", "1", "nameAsWritten", "Web Mill", "validFrom", "abt 1790")));
        saved(editor.submit(at, at + "/names/" + n.placeNameId() + "/delete", Map.of("version", "2")));
        saved(editor.submit(at, at + "/names/" + n.placeNameId() + "/restore", Map.of("version", "3")));
        String version = version(id);
        saved(editor.submit(at, at, Map.of("version", version, "placeType", "COUNTY", "note", "", "reason", "a unit")));
        assertThat(f.places().get(f.admin, id).coordinates()).as("the emptied fields are emptied").isNull();
        assertThat(editor.submit(at, at, Map.of("version", version, "note", "late")).statusCode()).isEqualTo(409);
        saved(editor.submit(at, at + "/delete", Map.of("version", version(id))));
        assertThat(text(page(editor, at))).contains("Deleted", "Restore Place").doesNotContain("Add a Name", "Add a jurisdiction");
        assertThat(page(editor, "/places?name=webmill")).doesNotContain(id.toString());
        assertThat(page(editor, "/places?name=webmill&deleted=true")).contains(id.toString());
        saved(editor.submit(at, at + "/restore", Map.of("version", version(id))));
    }

    private String version(UUID id) {
        return String.valueOf(f.places().get(f.admin, id).version());
    }

    /** D4-18: a cycle is saved like any link, and the pages of its Places show it with its periods. */
    @Test
    void aCycleIsShownForAttentionAndNotRefused() {
        Place a = f.place("Webcycle A");
        Place b = f.place("Webcycle B");
        f.link(a, b, "1800", null);
        WebSession editor = signedIn("editor1");
        assertThat(text(page(editor, at(b)))).doesNotContain("For attention");
        saved(editor.submit(at(b), at(b) + "/jurisdictions", Map.of("other", a.friendlyId(), "kind", "JUDICIAL", "basis", "CLAIMED", "validTo", "1850")));
        for (Place p : List.of(a, b)) {
            assertThat(text(page(signedIn("viewer1"), at(p)))).contains("For attention", "would lie within itself at one time. Nothing was changed or refused.",
                    b.label() + " within " + a.label() + " ( judicial , claimed , until 1850 )", "from 1800");
        }
    }

    /** Item 7, on the page that People and Places share. */
    @Test
    void aDateIsProposedConfirmedAndCleared() {
        Place p = f.places().create(f.editor, PlaceInput.NONE, new NameInput("Webdated Place", null, "abt March 1838", null, ProvenanceInput.NONE));
        JurisdictionLink l = f.links().create(f.editor, p.placeId(), f.county("Webdated County").placeId(), new Details(JurisdictionKind.CIVIL, null,
                null, "abt March 1838", ProvenanceInput.NONE));
        WebSession editor = signedIn("editor1");
        String ofName = at(p) + "/names/" + f.names(p).get(0).placeNameId() + "/dates/VALID_FROM";
        String ofLink = at(p) + "/jurisdictions/" + l.linkId() + "/dates/VALID_TO";
        Map<String, String> form = new HashMap<>(Map.of("version", "1", "action", "confirm", "proposed", "true", "form", "POINT", "calendar", "UNSPECIFIED",
                "yearStart", "UNSPECIFIED", "year1", "1838", "month1", "3", "modifier1", "ABOUT"));
        for (String date : List.of(ofName, ofLink)) {
            String html = page(editor, date);
            assertThat(text(html)).contains("Webdated Place", "Proposed reading about March 1838 (month precision, calendar not stated, start of the year not stated)",
                    "not stored until you confirm it");
            assertThat(html).contains("href=\"" + at(p) + "\"");
        }
        assertThat(f.names(p).get(0).validFrom().interpretation()).as("showing a proposal stores nothing").isEqualTo(DateInterpretation.NOT_INTERPRETED);
        for (String date : List.of(ofName, ofLink)) {
            saved(editor.submit(date, date, form));
            assertThat(editor.submit(date, date, form).statusCode()).as("confirmed from a page that is out of date").isEqualTo(409);
        }
        assertThat(f.names(p).get(0).validFrom().interpretation().first().month()).isEqualTo(3);
        assertThat(f.names(p).get(0).validFrom().origin()).isEqualTo(InterpretationOrigin.PARSER_CONFIRMED);
        assertThat(f.links().get(f.admin, l.linkId()).validTo().interpretation().first().year()).isEqualTo(1838);
        assertThat(text(page(editor, at(p)))).contains("read as about March 1838 (month precision");
        saved(editor.submit(ofLink, ofLink, Map.of("version", "2", "action", "clear")));
        assertThat(f.links().get(f.admin, l.linkId()).validTo().interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
        assertThat(editor.get(ofName.replace("FROM", "TO")).statusCode()).as("no such date").isEqualTo(404);
        assertThat(editor.get(ofLink.replace("_TO", "_FROM")).statusCode()).isEqualTo(404);
    }

    /** What is wrong is refused with a reason a researcher can act on, and nothing is stored. */
    @Test
    void invalidInputIsExplained() {
        WebSession editor = signedIn("editor1");
        Place p = f.place("Webstrict Place");
        assertThat(f.people.added(() -> {
            refused(editor.submit("/places", "/places", Map.of("latitude", "39,1", "longitude", "-78.2")), "The latitude is a number of degrees from -90 to 90");
            refused(editor.submit("/places", "/places", Map.of("latitude", "39.1")), "Latitude and longitude are entered together.");
            refused(editor.submit("/places", "/places", Map.of("validFrom", "1838")), "The Name as written");
            refused(editor.submit(at(p), at(p) + "/jurisdictions", Map.of("other", p.friendlyId(), "kind", "CIVIL")), "A Place does not lie within itself.");
            assertThat(editor.submit(at(p), at(p) + "/jurisdictions", Map.of("other", "PL99999", "kind", "CIVIL")).statusCode()).isEqualTo(404);
            assertThat(editor.submit(at(p), at(p) + "/jurisdictions", Map.of("other", p.friendlyId(), "kind", "FORMED_FROM")).statusCode()).isEqualTo(400);
        })).isEmpty();
    }

    private static void refused(HttpResponse<String> r, String why) {
        assertThat(r.statusCode()).isEqualTo(400);
        assertThat(text(r.body())).contains(why);
    }

    /** SEC-002, SEC-003 over HTTP, with every page for every role. */
    @Test
    void everyPageRendersForEveryRole_andAViewerSeesNoForms() {
        Place p = f.places().create(f.editor, new PlaceInput("COUNTY", null, null, null, null, "a note"), new NameInput("Webrole Place", "CURRENT", "1838", "1850",
                new ProvenanceInput(null, null, "margin")));
        f.links().create(f.editor, p.placeId(), f.place("Webrole State").placeId(), new Details(JurisdictionKind.CIVIL, JurisdictionBasis.CLAIMED, "1838", null,
                ProvenanceInput.NONE));
        String date = at(p) + "/names/" + f.names(p).get(0).placeNameId() + "/dates/VALID_TO";
        for (String user : List.of("admin1", "editor1", "viewer1")) {
            WebSession s = signedIn(user);
            assertThat(page(s, "/places")).contains("Webrole Place");
            assertThat(text(page(s, at(p)))).contains("Webrole Place", "Current", "1838", "margin", "claimed", "a note", "Change history");
            page(s, "/places?deleted=true&name=webrole");
            assertThat(s.get("/places/" + UUID.randomUUID()).statusCode()).isEqualTo(404);
            assertThat(s.get("/places/not-a-uuid").statusCode()).isBetween(400, 404);
            assertThat(s.get(date).statusCode()).isEqualTo(user.equals("viewer1") ? 403 : 200);
        }
        WebSession viewer = signedIn("viewer1");
        assertThat(page(viewer, at(p))).doesNotContain("Add a Name", "Delete Place", "Add a jurisdiction", "Correct", ">interpret<", "Look up");
        assertThat(page(viewer, "/places")).doesNotContain("New Place");
        for (String action : List.of("/places", at(p), at(p) + "/names", at(p) + "/delete")) {
            assertThat(viewer.submit("/places", action, Map.of("version", "1", "nameAsWritten", "x")).statusCode()).as(action).isEqualTo(403);
        }
        assertThat(signedIn("editor1").postRaw("/places", Map.of()).statusCode()).as("without the token").isEqualTo(403);
        assertThat(new WebSession(app).get("/places").statusCode()).as("nobody is signed in").isEqualTo(302);
    }

    /** SEC-007 over HTTP: the Record in which a Name and a link were found shows only to those who may see it. */
    @Test
    void sec007_aRestrictedRecordIsNotDisclosedOverHttp() {
        f.people.record(Restriction.NORMAL);
        ArchivalRecord hidden = f.people.record(Restriction.RESTRICTED);
        assertThat(hidden.friendlyId()).as("the forms show R00001 as an example").isNotEqualTo("R00001");
        ProvenanceInput found = new ProvenanceInput(hidden.friendlyId(), null, null);
        Place p = f.places().create(f.admin, PlaceInput.NONE, new NameInput("Websourced Place", null, null, null, found));
        f.links().create(f.admin, p.placeId(), f.county("Websourced County").placeId(), new Details(JurisdictionKind.CIVIL, null, null, null, found));
        for (String user : List.of("editor1", "viewer1")) {
            assertThat(page(signedIn(user), at(p))).contains("Websourced Place").doesNotContain(hidden.friendlyId(), hidden.recordId().toString());
        }
        assertThat(page(signedIn("admin1"), at(p))).contains(hidden.friendlyId());
    }

    /** Finding 115-01 over HTTP: for a Name and a link, in both fields, what is withheld is neither erased nor replaced. */
    @Test
    void sec007_aWithheldReferenceSurvivesTheEditorsForm() {
        ArchivalRecord open = f.people.record(Restriction.NORMAL);
        ArchivalRecord hidden = f.people.record(Restriction.RESTRICTED);
        var citations = f.people.rx.records().citations();
        Citation ofOpen = citations.create(f.admin, null, open.recordId(), "p. 2", null, null);
        Citation ofHidden = citations.create(f.admin, null, hidden.recordId(), "p. 1", null, null);
        assertThat(List.of(hidden.friendlyId(), ofHidden.friendlyId())).as("the examples that the forms show").doesNotContain("R00001", "CT00001");
        ProvenanceInput found = new ProvenanceInput(hidden.friendlyId(), ofHidden.friendlyId(), null);
        Place p = f.places().create(f.admin, PlaceInput.NONE, new NameInput("Webkept Place", null, null, null, found));
        PlaceName n = f.names(p).get(0);
        JurisdictionLink l = f.links().create(f.admin, p.placeId(), f.county("Webkept County").placeId(), new Details(JurisdictionKind.CIVIL, null, null, null, found));
        Provenance withheld = new Provenance(hidden.recordId(), ofHidden.citationId(), null);
        WebSession editor = signedIn("editor1");
        WebSession admin = signedIn("admin1");
        record Form(String action, Map<String, String> fields, String note, Supplier<Provenance> stored) { }
        for (Form form : List.of(new Form(at(p) + "/names/" + n.placeNameId(), Map.of("nameAsWritten", "Webkept Place"), "nameNote", () -> f.stored(n)),
                new Form(at(p) + "/jurisdictions/" + l.linkId(), Map.of("kind", "CIVIL", "basis", "UNKNOWN"), "note", () -> f.stored(l)))) {
            Function<Map<String, String>, Map<String, String>> with = more -> {
                Map<String, String> all = new HashMap<>(form.fields());
                all.putAll(more);
                return all;
            };
            saved(editor.submit(at(p), form.action(), with.apply(Map.of("version", "1", "record", "", "citation", "", form.note(), "a remark"))));
            Provenance kept = new Provenance(withheld.recordId(), withheld.citationId(), "a remark");
            assertThat(form.stored().get()).isEqualTo(kept);
            assertThat(f.people.added(() -> {
                Set<String> pages = new HashSet<>();
                for (Map<String, String> entry : List.of(Map.of("record", open.friendlyId()), Map.of("record", hidden.friendlyId()), Map.of("record", "R99998"),
                        Map.of("citation", ofOpen.friendlyId()), Map.of("citation", ofHidden.friendlyId()), Map.of("citation", "CT99998"),
                        Map.of("record", open.friendlyId(), "citation", ofOpen.friendlyId()))) {
                    Map<String, String> fields = new HashMap<>(Map.of("version", "2", "record", "", "citation", "", form.note(), "another"));
                    fields.putAll(entry);
                    HttpResponse<String> r = editor.submit(at(p), form.action(), with.apply(fields));
                    assertThat(r.statusCode()).as(entry.toString()).isEqualTo(403);
                    pages.add(text(r.body()));
                }
                assertThat(pages).as("one page for every entry").singleElement().asString().contains("Not permitted")
                        .doesNotContain(hidden.friendlyId(), ofHidden.friendlyId(), hidden.recordId().toString(), ofHidden.citationId().toString());
                assertThat(editor.submit(at(p), form.action(), with.apply(Map.of("version", "1", "record", "", "citation", ""))).statusCode()).as("stale").isEqualTo(409);
            })).isEmpty();
            assertThat(form.stored().get()).isEqualTo(kept);
            assertThat(page(editor, at(p))).contains("a remark").doesNotContain(hidden.friendlyId(), ofHidden.friendlyId(), hidden.recordId().toString(),
                    ofHidden.citationId().toString());

            saved(admin.submit(at(p), form.action(), with.apply(Map.of("version", "2", "record", open.friendlyId(), "citation", ofOpen.friendlyId()))));
            assertThat(form.stored().get()).isEqualTo(new Provenance(open.recordId(), ofOpen.citationId(), null));
            saved(editor.submit(at(p), form.action(), with.apply(Map.of("version", "3", "record", "", "citation", ofOpen.friendlyId()))));
            assertThat(form.stored().get()).as("what the Editor sees, the Editor corrects").isEqualTo(new Provenance(null, ofOpen.citationId(), null));
        }
    }

    /** Finding 115-02 on the page: a complete and an incomplete search, each with and without a cycle. */
    @Test
    void whatTheSearchForCyclesFoundIsToldAsItIs() {
        String claim = "would lie within itself";
        String more = "There may be more: the search ended at its limit.";
        String open = "is not known: none was found before the search ended at its limit.";
        WebSession viewer = signedIn("viewer1");
        assertThat(text(page(viewer, at(f.manyWays("Weball None", 2, "1800"))))).doesNotContain(claim, more, open, "For attention", "Not fully checked");
        assertThat(text(page(viewer, at(f.manyWays("Weball Found", 2, "1950"))))).contains("For attention", claim).doesNotContain(more, open, "Not fully checked");
        assertThat(text(page(viewer, at(f.manyWays("Webpart None", 15, "1800"))))).doesNotContain(claim, more, "For attention")
                .contains("Not fully checked", open);
        assertThat(text(page(viewer, at(f.manyWays("Webpart Found", 15, "1950"))))).contains("For attention", claim, more).doesNotContain(open, "Not fully checked");
    }

    /** Item 8. */
    @Test
    void theAdministratorManagesPlaceTypesAndPlaceNameTypes() {
        WebSession admin = signedIn("admin1");
        assertThat(page(admin, "/vocabularies")).contains("Place name types", "HISTORICAL", "Place types", "COUNTY");
        saved(admin.submit("/vocabularies", "/vocabularies/PLACE_NAME_TYPE", Map.of("code", "SPOKEN", "label", "Spoken name")));
        saved(admin.submit("/vocabularies", "/place-types", Map.of("code", "TOWN", "label", "Town", "category", "LOCALITY")));
        WebSession editor = signedIn("editor1");
        assertThat(page(editor, "/places")).contains("Spoken name", "value=\"TOWN\"");
        saved(admin.submit("/vocabularies", "/place-types/TOWN", Map.of("version", "1", "label", "Town", "retired", "true")));
        assertThat(page(editor, "/places")).doesNotContain("value=\"TOWN\"");
        assertThat(admin.submit("/vocabularies", "/place-types/TOWN", Map.of("version", "1", "label", "Late")).statusCode()).isEqualTo(409);
        assertThat(editor.submit("/places", "/place-types", Map.of("code", "X", "label", "X", "category", "OTHER")).statusCode()).isEqualTo(403);
    }

    /** What a researcher typed is shown as text, never as markup. */
    @Test
    void enteredTextIsEscaped() {
        Place p = f.places().create(f.editor, new PlaceInput(null, "<b>near</b>", "39.1", "-78.2", "<u>exact</u>", "<b>note</b>"),
                new NameInput("<script>alert(1)</script>", null, "<i>1838</i>", null, new ProvenanceInput(null, null, "<u>margin</u>")));
        f.link(p, f.place("<script>alert(2)</script>"));
        WebSession s = signedIn("editor1");
        for (String path : List.of("/places?name=script", at(p), at(p) + "?find=script", at(p) + "/names/" + f.names(p).get(0).placeNameId() + "/dates/VALID_FROM")) {
            assertThat(page(s, path)).contains("&lt;script&gt;").doesNotContain("<script>alert", "<b>note", "<b>near", "<i>1838", "<u>margin", "<u>exact");
        }
    }
}
