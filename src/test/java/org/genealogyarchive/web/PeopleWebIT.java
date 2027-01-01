package org.genealogyarchive.web;

import org.genealogyarchive.boot.ProcessLauncher;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.dates.CalendarSystem;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.people.IdentityProposal;
import org.genealogyarchive.people.IdentityState;
import org.genealogyarchive.people.Person;
import org.genealogyarchive.people.PersonName;
import org.genealogyarchive.people.PersonRelationship;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.people.RelationshipService.Details;
import org.genealogyarchive.testsupport.ArchiveFixtures;
import org.genealogyarchive.testsupport.PeopleFixture;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** The People pages through the real web process (plan s.7, items 1 to 3, 7 and 8; UI-001, UI-003, UI-006, S-002). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PeopleWebIT {

    PeopleFixture f;
    ConfigurableApplicationContext app;

    @BeforeAll
    void setUp(@TempDir Path temp) throws IOException {
        f = PeopleFixture.create(temp);
        InstallationConfig base = TestDatabase.installationConfig(f.rx.fx.db.settings());
        app = ProcessLauncher.startWeb(new InstallationConfig(base.sourceFile(), base.database(), base.server(), base.logging(),
                Map.of(f.rx.fx.volumeId, f.rx.fx.volumeRoot), new FileSettings(Optional.of(f.rx.fx.staging), Optional.of(f.rx.fx.cache),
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
        Matcher m = Pattern.compile("/people/([0-9a-f-]{36})").matcher(WebSession.location(r));
        assertThat(m.find()).as(WebSession.location(r)).isTrue();
        return UUID.fromString(m.group(1));
    }

    /** A page's text without its markup. */
    private static String text(String html) {
        return html.replaceAll("(?s)<[^>]*>", " ").replaceAll("\\s+", " ");
    }

    @Test
    void s002_findByAnyDocumentedName() {
        Person p = f.person("Hepzibah Example");
        f.persons().addName(f.editor, p.personId(), NameInput.of("Hepsy Vandersample", "NICKNAME"));
        WebSession viewer = signedIn("viewer1");
        assertThat(page(viewer, "/people?name=vandersam")).contains("/people/" + p.personId(), "Hepzibah Example", "Hepsy Vandersample");
        assertThat(page(viewer, "/people?name=nobodyhasthis")).contains("No Persons.");
        assertThat(WebSession.location(viewer.get("/people/find?id=" + p.friendlyId().toLowerCase()))).endsWith("/people/" + p.personId());
        assertThat(viewer.get("/people/find?id=P99999").statusCode()).isEqualTo(404);
    }

    /** UI-003, A-003: an empty form makes a Person. */
    @Test
    void ui003_aMinimalPersonNeedsNothing() {
        WebSession editor = signedIn("editor1");
        UUID id = created(editor.submit("/people", "/people", Map.of()));
        assertThat(text(page(editor, "/people/" + id))).contains("(name not known)", "No Name is known.", "No relationships recorded.", "Not known");
        assertThat(f.persons().get(f.viewer, id).livingStatus().name()).isEqualTo("UNKNOWN");
    }

    /** UI-001: one line for each Person, with the living status if it is known. */
    @Test
    void ui001_theListHasOneLineForEachPerson() {
        Person p = f.persons().create(f.editor, org.genealogyarchive.people.LivingStatus.DECEASED, null, NameInput.of("Oneline Example", null));
        f.persons().addName(f.editor, p.personId(), NameInput.of("Oneline Sample", null));
        String html = page(signedIn("viewer1"), "/people?name=oneline");
        assertThat(html.split("<tr>", -1)).as("a heading and one line").hasSize(3);
        assertThat(text(html)).contains(p.friendlyId() + " Oneline Example Oneline Sample Deceased");
    }

    @Test
    void namesAndRelationshipsInTheBrowser() {
        WebSession editor = signedIn("editor1");
        UUID mother = created(editor.submit("/people", "/people", Map.of("nameAsWritten", "Martha Example", "nameType", "BIRTH", "given", "Martha",
                "surname", "Example", "validFrom", "abt 1820", "livingStatus", "DECEASED", "note", "line one\nline two")));
        Person child = f.person("Child Lookup");
        String at = "/people/" + mother;
        saved(editor.submit(at, at + "/names", Map.of("nameAsWritten", "Martha Sample", "nameType", "MARRIED")));
        List<PersonName> names = f.names(f.persons().get(f.admin, mother));
        assertThat(names).extracting(PersonName::nameAsWritten).containsExactly("Martha Example", "Martha Sample");
        saved(editor.submit(at, at + "/names/" + names.get(1).personNameId() + "/prefer", Map.of("version",
                String.valueOf(f.persons().get(f.admin, mother).version()))));
        assertThat(page(editor, at)).contains("<h1>Martha Sample</h1>");

        // The other Person is looked up by Name; the form offers every type in both directions.
        String looked = page(editor, at + "?find=child+look");
        assertThat(looked).contains(child.friendlyId(), "Child Lookup", "B:PARENT_CHILD", "A:PARENT_CHILD", "A:SPOUSE").doesNotContain("B:SPOUSE");
        saved(editor.submit(at, at + "/relationships", Map.of("role", "B:PARENT_CHILD", "other", child.friendlyId(), "qualifier", "BIOLOGICAL",
                "periodStart", "", "periodEnd", "", "record", "", "citation", "", "note", "the family Bible")));
        PersonRelationship r = f.relationships().ofPerson(f.admin, mother).get(0).relationship();
        assertThat(r.personAId()).as("the child's page calls her the parent").isEqualTo(mother);
        assertThat(text(page(editor, "/people/" + child.personId()))).contains("Parent biological", "Martha Sample", "the family Bible");
        assertThat(text(page(editor, at))).contains("Child biological");

        saved(editor.submit(at, at + "/relationships/" + r.relationshipId(), Map.of("version", "1", "qualifier", "ADOPTIVE", "note", "the deed")));
        assertThat(editor.submit(at, at + "/relationships/" + r.relationshipId(), Map.of("version", "1", "qualifier", "STEP")).statusCode())
                .as("stale").isEqualTo(409);
        // The relationship is not reached through someone it does not name.
        String stranger = "/people/" + f.person("Stranger").personId();
        assertThat(editor.submit(stranger, stranger + "/relationships/" + r.relationshipId() + "/withdraw", Map.of("version", "2")).statusCode()).isEqualTo(404);
        saved(editor.submit(at, at + "/relationships/" + r.relationshipId() + "/withdraw", Map.of("version", "2", "reason", "another Martha")));
        assertThat(text(page(editor, at))).contains("(withdrawn)", "another Martha");

        PersonName n = names.get(0);
        saved(editor.submit(at, at + "/names/" + n.personNameId() + "/delete", Map.of("version", String.valueOf(n.version()))));
        saved(editor.submit(at, at + "/names/" + n.personNameId() + "/restore", Map.of("version", String.valueOf(n.version() + 1))));
        String version = String.valueOf(f.persons().get(f.admin, mother).version());
        saved(editor.submit(at, at, Map.of("version", version, "livingStatus", "UNKNOWN", "note", "", "reason", "not stated")));
        assertThat(editor.submit(at, at, Map.of("version", version, "note", "late")).statusCode()).isEqualTo(409);
        saved(editor.submit(at, at + "/delete", Map.of("version", String.valueOf(f.persons().get(f.admin, mother).version()))));
        assertThat(text(page(editor, at))).contains("Deleted", "Restore Person").doesNotContain("Add a Name");
        assertThat(page(editor, "/people?name=martha")).doesNotContain(mother.toString());
        assertThat(page(editor, "/people?name=martha&deleted=true")).contains(mother.toString());
        saved(editor.submit(at, at + "/restore", Map.of("version", String.valueOf(f.persons().get(f.admin, mother).version()))));
    }

    /** Item 7: the page proposes, the researcher confirms; a corrected expression is marked; the reading can be cleared. */
    @Test
    void aDateIsProposedConfirmedStaleAndCleared() {
        Person p = f.persons().create(f.editor, null, null, new NameInput("Dated Web", null, null, null, null, null, "abt March 1847", null,
                ProvenanceInput.NONE));
        PersonName n = f.names(p).get(0);
        WebSession editor = signedIn("editor1");
        String at = "/people/" + p.personId();
        String date = at + "/names/" + n.personNameId() + "/dates/VALID_FROM";
        assertThat(text(page(editor, at))).contains("abt March 1847", "interpret").doesNotContain("read as");
        assertThat(text(page(editor, date))).contains("Proposed reading about March 1847 (month precision, calendar not stated, start of the year not stated)",
                "not stored until you confirm it", "Days it covers from", "the date is only approximate and may lie outside these days", "Julian calendar, year beginning 25 March: from");
        assertThat(stored(p).interpretation()).as("showing a proposal stores nothing").isEqualTo(DateInterpretation.NOT_INTERPRETED);

        Map<String, String> form = new HashMap<>(Map.of("version", "1", "action", "confirm", "proposed", "true", "form", "POINT", "calendar",
                "UNSPECIFIED", "yearStart", "UNSPECIFIED", "year1", "1847", "month1", "3", "day1", "", "dual1", ""));
        form.putAll(Map.of("modifier1", "ABOUT", "year2", "", "month2", "", "day2", "", "dual2", "", "modifier2", "EXACT"));
        // Something filled in that the chosen form does not use is refused, not dropped.
        Map<String, String> surplus = new HashMap<>(form);
        surplus.put("year2", "1849");
        assertThat(editor.submit(date, date, surplus).statusCode()).isEqualTo(400);
        assertThat(stored(p).interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);
        saved(editor.submit(date, date, form));
        assertThat(stored(p).interpretation().form()).isEqualTo(DateForm.POINT);
        assertThat(stored(p).interpretation().first().month()).isEqualTo(3);
        assertThat(stored(p).interpretation().first().uncertain()).isFalse();
        assertThat(stored(p).interpretation().calendar()).isEqualTo(CalendarSystem.UNSPECIFIED);
        assertThat(stored(p).origin()).isEqualTo(InterpretationOrigin.PARSER_CONFIRMED);
        assertThat(text(page(editor, at))).contains("read as about March 1847 (month precision");
        assertThat(editor.submit(date, date, form).statusCode()).as("confirmed from a page that is out of date").isEqualTo(409);

        saved(editor.submit(at, at + "/names/" + n.personNameId(), Map.of("version", "2", "nameAsWritten", "Dated Web", "validFrom", "abt May 1847")));
        assertThat(text(page(editor, at))).contains("confirmed against earlier wording: abt March 1847");
        assertThat(text(page(editor, date))).contains("confirmed against earlier wording", "Proposed reading about May 1847");
        saved(editor.submit(date, date, Map.of("version", "3", "action", "clear")));
        assertThat(stored(p).interpretation()).isEqualTo(DateInterpretation.NOT_INTERPRETED);

        // A period, entered by the researcher in full.
        PersonRelationship r = f.relationships().create(f.editor, "SPOUSE", p.personId(), f.person("Period Web").personId(),
                new Details(null, "in the year of the flood", null, ProvenanceInput.NONE));
        String period = at + "/relationships/" + r.relationshipId() + "/dates/START";
        assertThat(text(page(editor, period))).contains("in the year of the flood", "Confirmed reading none").doesNotContain("Proposed reading");
        saved(editor.submit(period, period, Map.of("version", "1", "action", "confirm", "proposed", "false", "form", "BETWEEN", "calendar", "JULIAN",
                "year1", "1720", "dual1", "1721", "month1", "2", "uncertain1", "true", "year2", "1722")));
        var read = f.relationships().get(f.admin, r.relationshipId()).periodStart();
        assertThat(read.origin()).isEqualTo(InterpretationOrigin.RESEARCHER);
        assertThat(read.interpretation().calendar()).isEqualTo(CalendarSystem.JULIAN);
        assertThat(read.interpretation().first().uncertain()).isTrue();
        assertThat(read.interpretation().first().dualYear()).isEqualTo(1721);
        assertThat(editor.get(at + "/relationships/" + r.relationshipId() + "/dates/END").statusCode()).as("no such date").isEqualTo(404);
    }

    private org.genealogyarchive.dates.StoredHistoricalDate stored(Person p) {
        return f.names(p).get(0).validFrom();
    }

    /** UI-006: a question looks like a question, a decision like a decision. */
    @Test
    void identityDecisionsInTheBrowser() {
        WebSession editor = signedIn("editor1");
        Person a = f.person("Web Same A");
        Person b = f.person("Web Same B");
        String at = "/people/" + a.personId();
        saved(editor.submit(at, at + "/identity", Map.of("other", b.friendlyId(), "decision", "propose", "rationale", "one signature")));
        assertThat(text(page(editor, at))).contains("Proposed, not decided: the same individual as " + b.friendlyId(), "one signature")
                .doesNotContain("Resolved as the same");
        IdentityProposal p = f.identity().ofPerson(f.admin, a.personId()).decisions().get(0).proposal();
        String decide = at + "/identity/" + p.proposalId();
        assertThat(editor.submit(at, at + "/identity", Map.of("other", b.friendlyId(), "decision", "same")).statusCode()).isEqualTo(409);
        assertThat(editor.submit(at, decide, Map.of("version", "1", "decision", "maybe")).statusCode()).isEqualTo(400);
        saved(editor.submit(at, decide, Map.of("version", "1", "decision", "resolve", "rationale", "")));
        assertThat(text(page(editor, "/people/" + b.personId()))).contains("Resolved as the same individual as " + a.friendlyId(), "Web Same B");
        assertThat(editor.submit(at, decide, Map.of("version", "1", "decision", "reject")).statusCode()).isEqualTo(409);
        saved(editor.submit(at, decide, Map.of("version", "2", "decision", "reject", "rationale", "two graves")));
        assertThat(f.identity().get(f.admin, p.proposalId()).state()).isEqualTo(IdentityState.REJECTED);
        assertThat(text(page(editor, at))).contains("Decided not to be the same individual as", "two graves");

        // Navigation through resolved decisions, and a contradiction, are shown as what they are.
        Person c = f.person("Web Same C");
        f.same(a, c);
        f.same(c, b);
        assertThat(text(page(editor, at))).contains("Linked through other decisions (for navigation; not a decision)", "through " + c.friendlyId(),
                "For attention:", "are linked through other resolved decisions");
    }

    /** SEC-002, SEC-003 over HTTP, with every page for every role. */
    @Test
    void everyPageRendersForEveryRole_andAViewerSeesNoForms() {
        Person p = f.persons().create(f.editor, null, "a note", new NameInput("Role Web", null, null, null, null, "BIRTH", "1847", "1850",
                new ProvenanceInput(null, null, "margin")));
        f.relate("GUARDIAN_WARD", p, f.person("Ward Web"));
        String at = "/people/" + p.personId();
        String date = at + "/names/" + f.names(p).get(0).personNameId() + "/dates/VALID_TO";
        for (String user : List.of("admin1", "editor1", "viewer1")) {
            WebSession s = signedIn(user);
            assertThat(page(s, "/people")).contains("Role Web");
            assertThat(text(page(s, at))).contains("Role Web", "Birth name", "1847", "margin", "Ward", "a note", "Change history");
            page(s, "/people?deleted=true&name=role");
            assertThat(s.get("/people/" + UUID.randomUUID()).statusCode()).isEqualTo(404);
            assertThat(s.get("/people/not-a-uuid").statusCode()).isBetween(400, 404);
            if (!user.equals("viewer1")) {
                page(s, date);
            }
        }
        WebSession viewer = signedIn("viewer1");
        assertThat(page(viewer, at)).doesNotContain("Add a Name", "Delete Person", "Add a relationship", "Correct", ">interpret<");
        assertThat(page(viewer, "/people")).doesNotContain("New Person");
        assertThat(viewer.get(date).statusCode()).isEqualTo(403);
        for (String action : List.of("/people", at, at + "/names")) {
            assertThat(viewer.submit("/people", action, Map.of("version", "1", "nameAsWritten", "x")).statusCode()).as(action).isEqualTo(403);
        }
        assertThat(signedIn("editor1").postRaw("/people", Map.of()).statusCode()).as("without the token").isEqualTo(403);
        assertThat(new WebSession(app).get("/people").statusCode()).as("nobody is signed in").isEqualTo(302);
    }

    @Test
    void sec004_aRestrictedPersonIsAbsentOverHttp() {
        Person hidden = f.person("Hidden Webperson");
        Person open = f.person("Open Webperson");
        f.relate("SPOUSE", hidden, open);
        f.same(hidden, open);
        f.restrict(hidden);
        for (String user : List.of("editor1", "viewer1")) {
            WebSession s = signedIn(user);
            HttpResponse<String> there = s.get("/people/" + hidden.personId());
            UUID nobody = UUID.randomUUID();
            HttpResponse<String> absent = s.get("/people/" + nobody);
            assertThat(there.statusCode()).isEqualTo(404).isEqualTo(absent.statusCode());
            assertThat(stable(there.body()).replace(hidden.personId().toString(), "ID")).isEqualTo(stable(absent.body()).replace(nobody.toString(), "ID"));
            assertThat(s.get("/people/find?id=" + hidden.friendlyId()).statusCode()).isEqualTo(404);
            assertThat(page(s, "/people?name=webperson")).contains(open.friendlyId()).doesNotContain("Hidden Webperson", hidden.personId().toString());
            assertThat(page(s, "/people/" + open.personId() + "?find=webperson")).doesNotContain("Hidden Webperson", hidden.personId().toString(),
                    ">" + hidden.friendlyId());
        }
        assertThat(text(page(signedIn("admin1"), "/people/" + hidden.personId()))).contains("Hidden Webperson", "Restricted");
    }

    /** 111-02 over HTTP: the same page for every state, entry, order and rationale, with nothing of the hidden decision in it. */
    @Test
    void sec004_aRestrictedDecisionIsNotDisclosedOverHttp() {
        WebSession editor = signedIn("editor1");
        WebSession admin = signedIn("admin1");
        String refusal = null;
        for (IdentityState state : IdentityState.values()) {
            Person a = f.person("Webdecided A");
            Person b = f.person("Webdecided B");
            IdentityProposal i = f.identity().propose(f.admin, a.personId(), b.personId(), "Qwyjibo one");
            if (state != IdentityState.PROPOSED) {
                i = f.identity().resolve(f.admin, i.proposalId(), i.version(), "Qwyjibo two");
            }
            if (state == IdentityState.REJECTED) {
                i = f.identity().reject(f.admin, i.proposalId(), i.version(), "Qwyjibo three");
            }
            f.sql.sql("UPDATE gas.person_identity_proposal SET restriction = 'RESTRICTED', row_version = row_version + 1 WHERE proposal_id = :p")
                    .param("p", i.proposalId()).update();
            Map<String, List<String>> rows = f.rows("person_identity_proposal", "change_history");
            for (Person from : List.of(a, b)) {
                String at = "/people/" + from.personId();
                String other = (from == a ? b : a).friendlyId();
                for (String decision : List.of("propose", "same")) {
                    for (String rationale : List.of("", "a second deed")) {
                        HttpResponse<String> r = editor.submit(at, at + "/identity", Map.of("other", other, "decision", decision, "rationale", rationale));
                        String what = state + " " + decision + " '" + rationale + "'\n" + r.body();
                        assertThat(r.statusCode()).as(what).isEqualTo(403);
                        assertThat(text(r.body())).as(what).contains("Not permitted", "You do not have permission for this operation.")
                                .doesNotContain("Qwyjibo", "admin1", i.createdAt().toString().substring(0, 10), "rejected", "open identity decision", "decided");
                        refusal = refusal == null ? stable(r.body()) : refusal;
                        assertThat(stable(r.body())).as(what).isEqualTo(refusal);
                    }
                }
                assertThat(page(editor, at)).doesNotContain("Qwyjibo", "the same individual as");
                assertThat(text(page(admin, at))).contains("Qwyjibo one");
            }
            assertThat(f.rows("person_identity_proposal", "change_history")).as("nothing changed, nothing added").isEqualTo(rows);
            String at = "/people/" + a.personId();
            HttpResponse<String> told = admin.submit(at, at + "/identity", Map.of("other", b.friendlyId(), "decision", "propose", "rationale", ""));
            assertThat(told.statusCode()).isEqualTo(state == IdentityState.REJECTED ? 400 : 409);
            assertThat(text(told.body())).contains(state == IdentityState.REJECTED ? "Qwyjibo three" : "already have an open identity decision");
        }
        // D4-29: a rejection that the Editor may see is shown, and a rationale is enough.
        Person a = f.person("Webvisible A");
        Person b = f.person("Webvisible B");
        IdentityProposal i = f.identity().propose(f.admin, a.personId(), b.personId(), null);
        f.identity().reject(f.admin, i.proposalId(), i.version(), "ages differ");
        String at = "/people/" + a.personId();
        HttpResponse<String> told = editor.submit(at, at + "/identity", Map.of("other", b.friendlyId(), "decision", "same", "rationale", ""));
        assertThat(told.statusCode()).isEqualTo(400);
        assertThat(text(told.body())).contains("ages differ", "admin1", "They can be proposed again with a rationale.");
        saved(editor.submit(at, at + "/identity", Map.of("other", b.friendlyId(), "decision", "propose", "rationale", "a second deed")));
    }

    /** 111-01 over HTTP: "Prefer" prefers the row it stands in, also if another Name has its wording and its place. */
    @Test
    void p001_thePreferredNameIsTheRowThatWasChosen() {
        Person p = f.persons().create(f.editor, null, null, NameInput.of("Rowwise Example", "BIRTH"));
        f.persons().addName(f.editor, p.personId(), new NameInput("Rowwise Example", null, null, null, null, "MARRIED", null, null,
                new ProvenanceInput(null, null, "the second register")));
        f.sql.sql("UPDATE gas.person_name SET sequence_number = 1 WHERE person_id = :p").param("p", p.personId()).update();
        List<PersonName> names = f.names(p);
        WebSession editor = signedIn("editor1");
        String at = "/people/" + p.personId();
        for (PersonName n : List.of(names.get(1), names.get(0))) {
            String version = String.valueOf(f.again(p).version());
            saved(editor.submit(at, at + "/names/" + n.personNameId() + "/prefer", Map.of("version", version)));
            assertThat(f.column("person", "person_id", p.personId(), "display_name_id")).isEqualTo(n.personNameId().toString());
            assertThat(f.again(p).version()).isEqualTo(Long.parseLong(version) + 1);
            assertThat(text(page(editor, at))).contains("Rowwise Example (Name 1 [n" + n.personNameId().toString().substring(24) + "])");
            assertThat(editor.submit(at, at + "/names/" + n.personNameId() + "/prefer", Map.of("version", version)).statusCode()).as("stale").isEqualTo(409);
        }
    }

    /** The token and any error reference differ from page to page. */
    private static String stable(String html) {
        return html.replaceAll("(name=\"_csrf\" value=\")[^\"]*", "$1").replaceAll("(value=\")[^\"]*(\" name=\"_csrf\")", "$1$2");
    }

    /** Item 8. */
    @Test
    void theAdministratorManagesNameAndRelationshipTypes() {
        WebSession admin = signedIn("admin1");
        assertThat(page(admin, "/vocabularies")).contains("Person name types", "NICKNAME", "Relationship types", "GRANDPARENT_GRANDCHILD");
        saved(admin.submit("/vocabularies", "/vocabularies/PERSON_NAME_TYPE", Map.of("code", "STAGE", "label", "Stage name")));
        saved(admin.submit("/vocabularies", "/relationship-types", Map.of("code", "GODPARENT", "label", "Godparent", "inverseLabel", "Godchild",
                "directed", "true", "category", "SOCIAL")));
        saved(admin.submit("/vocabularies", "/relationship-types/GODPARENT", Map.of("version", "1", "label", "Godparent", "inverseLabel", "Godchild",
                "retired", "true")));
        WebSession editor = signedIn("editor1");
        assertThat(page(editor, "/people")).contains("Stage name");
        assertThat(page(editor, "/people/" + f.person("Types Web").personId())).doesNotContain("A:GODPARENT");
        assertThat(editor.submit("/people", "/relationship-types", Map.of("code", "X", "label", "X", "category", "OTHER")).statusCode()).isEqualTo(403);
    }

    /** What a researcher typed is shown as text, never as markup. */
    @Test
    void enteredTextIsEscaped() {
        Person p = f.persons().create(f.editor, null, "<b>note</b>", new NameInput("<script>alert(1)</script>", null, null, null, null, null,
                "<i>1847</i>", null, new ProvenanceInput(null, null, "<u>margin</u>")));
        WebSession s = signedIn("editor1");
        for (String path : List.of("/people?name=script", "/people/" + p.personId(),
                "/people/" + p.personId() + "/names/" + f.names(p).get(0).personNameId() + "/dates/VALID_FROM")) {
            assertThat(page(s, path)).contains("&lt;script&gt;").doesNotContain("<script>alert", "<b>note", "<i>1847", "<u>margin");
        }
    }
}
