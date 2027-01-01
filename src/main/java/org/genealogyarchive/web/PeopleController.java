package org.genealogyarchive.web;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.dates.CalendarSystem;
import org.genealogyarchive.dates.DateExpressionParser;
import org.genealogyarchive.dates.DateForm;
import org.genealogyarchive.dates.DateInterpretation;
import org.genealogyarchive.dates.DateModifier;
import org.genealogyarchive.dates.DatePoint;
import org.genealogyarchive.dates.DateWords;
import org.genealogyarchive.dates.InterpretationOrigin;
import org.genealogyarchive.dates.StoredHistoricalDate;
import org.genealogyarchive.dates.YearStart;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.people.IdentityProposal;
import org.genealogyarchive.people.LivingStatus;
import org.genealogyarchive.people.PeopleServices;
import org.genealogyarchive.people.Person;
import org.genealogyarchive.people.PersonIdentityService.DecisionView;
import org.genealogyarchive.people.PersonIdentityService.IdentityView;
import org.genealogyarchive.people.PersonRelationship;
import org.genealogyarchive.people.PersonService;
import org.genealogyarchive.people.PersonService.NameDate;
import org.genealogyarchive.people.PersonService.NameInput;
import org.genealogyarchive.people.PersonService.NameView;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.people.RelationshipService.Details;
import org.genealogyarchive.people.RelationshipService.PeriodDate;
import org.genealogyarchive.people.RelationshipService.RelationshipView;
import org.genealogyarchive.people.RelationshipType;
import org.genealogyarchive.records.RecordsServices;
import org.genealogyarchive.records.Vocabulary;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Persons, their Names, relationships and identity decisions in the browser (plan s.7, items 1 to 3 and 7). Each view is
 * built from the services' actor-filtered results. The page of a date shows what the parser reads in the expression as a
 * proposal: it is stored only when the researcher confirms it (D4-06).
 */
@Controller
public class PeopleController {

    private final PeopleServices people;
    private final RecordsServices records;
    private final HistoryService history;
    private final WebActors actors;

    public PeopleController(PeopleServices people, RecordsServices records, HistoryService history, WebActors actors) {
        this.people = people;
        this.records = records;
        this.history = history;
        this.actors = actors;
    }

    /** A Name as its form sends it. */
    public record NameForm(String nameAsWritten, String prefix, String given, String surname, String suffix, String nameType,
                           String validFrom, String validTo, String record, String citation, String nameNote) {

        NameInput input() {
            return new NameInput(nameAsWritten, given, surname, prefix, suffix, nameType, validFrom, validTo,
                    new ProvenanceInput(record, citation, nameNote));
        }

        boolean blank() {
            for (String s : new String[]{nameAsWritten, prefix, given, surname, suffix, nameType, validFrom, validTo, record,
                    citation, nameNote}) {
                if (s != null && !s.isBlank()) {
                    return false;
                }
            }
            return true;
        }
    }

    public record RelationshipForm(String qualifier, String periodStart, String periodEnd, String record, String citation,
                                   String note) {

        Details details() {
            return new Details(qualifier, periodStart, periodEnd, new ProvenanceInput(record, citation, note));
        }
    }

    /** One point of a date as its form sends it. */
    public record PointForm(Integer year, Integer dualYear, Integer month, Integer day, DateModifier modifier, boolean uncertain) {

        static PointForm of(DatePoint p) {
            return p == null ? new PointForm(null, null, null, null, DateModifier.EXACT, false)
                    : new PointForm(p.year(), p.dualYear(), p.month(), p.day(), p.modifier(), p.uncertain());
        }

        DatePoint point() {
            return new DatePoint(year, month, day, modifier, uncertain, dualYear);
        }
    }

    /** A date in the page: the expression, its interpretation in words, and where it is interpreted. */
    public record DateView(String expression, String words, boolean stale, String interpretedExpression, String path) {

        static DateView of(StoredHistoricalDate d, String path) {
            return d == null ? null : new DateView(d.expression(), DateWords.describe(d.interpretation()), d.interpretationStale(),
                    d.interpretedExpression(), path);
        }
    }

    public record NameLine(NameView view, DateView from, DateView to) {
    }

    public record RelationshipLine(RelationshipView view, DateView start, DateView end) {
    }

    // ---- Persons ---------------------------------------------------------------------------------

    @GetMapping("/people")
    public String list(@RequestParam(required = false) String name, @RequestParam(defaultValue = "false") boolean deleted,
                       Model model, Authentication authentication) {
        Actor actor = actors.require(authentication);
        boolean canEdit = AccessPolicy.allows(actor, Permission.EDIT_RECORDS);
        model.addAttribute("people", people.persons().list(actor, name, deleted, 500));
        model.addAttribute("name", name);
        model.addAttribute("showingDeleted", deleted && canEdit);
        model.addAttribute("canEdit", canEdit);
        model.addAttribute("activeNameTypes", records.vocabularies().active(actor, Vocabulary.PERSON_NAME_TYPE));
        return "people";
    }

    /** Everything is optional: a Person whose Name is not known is a Person (A-003). */
    @PostMapping("/people")
    public String create(@RequestParam(required = false) LivingStatus livingStatus, @RequestParam(required = false) String note,
                         @ModelAttribute NameForm form, Authentication authentication) {
        Person p = people.persons().create(actors.require(authentication), livingStatus, note, form.blank() ? null : form.input());
        return page(p.personId());
    }

    @GetMapping("/people/find")
    public String find(@RequestParam String id, Authentication authentication) {
        return page(people.persons().getByFriendlyId(actors.require(authentication), id).personId());
    }

    @GetMapping("/people/{id}")
    public String detail(@PathVariable UUID id, @RequestParam(required = false) String find, Model model,
                         Authentication authentication) {
        Actor actor = actors.require(authentication);
        Person person = people.persons().get(actor, id);
        List<NameView> names = people.persons().names(actor, id);
        List<RelationshipView> relationships = people.relationships().ofPerson(actor, id);
        IdentityView identity = people.identity().ofPerson(actor, id);
        boolean mayEdit = AccessPolicy.allows(actor, Permission.EDIT_RECORDS);
        model.addAttribute("p", person);
        model.addAttribute("names", names.stream().map(n -> new NameLine(n,
                DateView.of(n.name().validFrom(), "/people/" + id + "/names/" + n.name().personNameId() + "/dates/VALID_FROM"),
                DateView.of(n.name().validTo(), "/people/" + id + "/names/" + n.name().personNameId() + "/dates/VALID_TO"))).toList());
        model.addAttribute("relationships", relationships.stream().map(r -> new RelationshipLine(r,
                DateView.of(r.relationship().periodStart(), "/people/" + id + "/relationships/" + r.relationship().relationshipId() + "/dates/START"),
                DateView.of(r.relationship().periodEnd(), "/people/" + id + "/relationships/" + r.relationship().relationshipId() + "/dates/END"))).toList());
        model.addAttribute("identity", identity);
        model.addAttribute("activeNameTypes", records.vocabularies().active(actor, Vocabulary.PERSON_NAME_TYPE));
        model.addAttribute("nameTypeLabels", records.vocabularies().labels(actor, Vocabulary.PERSON_NAME_TYPE));
        model.addAttribute("relationshipTypes", people.relationshipTypes().active(actor));
        model.addAttribute("qualifiers", people.relationships().qualifiers(actor));
        model.addAttribute("canEdit", mayEdit && !person.deleted());
        model.addAttribute("canLifecycle", mayEdit);
        // Looking up the other Person of a relationship or decision: by Name, in alphabetical order, nothing suggested.
        model.addAttribute("find", find);
        model.addAttribute("matches", find == null || find.isBlank() ? List.of() : people.persons().list(actor, find, false, 50).stream()
                .map(PersonService.PersonSummary::person).filter(x -> !x.personId().equals(id)).toList());
        List<ChangeRecord> changes = new ArrayList<>(people.persons().history(actor, id, history));
        for (RelationshipView r : relationships) {
            changes.addAll(people.relationships().history(actor, r.relationship().relationshipId(), history));
        }
        for (DecisionView d : identity.decisions()) {
            changes.addAll(people.identity().history(actor, d.proposal().proposalId(), history));
        }
        changes.sort(Comparator.comparing(ChangeRecord::occurredAt));
        model.addAttribute("history", changes);
        return "person";
    }

    @PostMapping("/people/{id}")
    public String correct(@PathVariable UUID id, @RequestParam long version, @RequestParam(required = false) LivingStatus livingStatus,
                          @RequestParam(required = false) String note, @RequestParam(required = false) String reason,
                          Authentication authentication) {
        people.persons().correct(actors.require(authentication), id, version, livingStatus, note, reason);
        return page(id);
    }

    @PostMapping("/people/{id}/delete")
    public String delete(@PathVariable UUID id, @RequestParam long version, @RequestParam(required = false) String reason,
                         Authentication authentication) {
        people.persons().delete(actors.require(authentication), id, version, reason);
        return page(id);
    }

    @PostMapping("/people/{id}/restore")
    public String restore(@PathVariable UUID id, @RequestParam long version, @RequestParam(required = false) String reason,
                          Authentication authentication) {
        people.persons().restore(actors.require(authentication), id, version, reason);
        return page(id);
    }

    // ---- Names -----------------------------------------------------------------------------------

    @PostMapping("/people/{id}/names")
    public String addName(@PathVariable UUID id, @ModelAttribute NameForm form, Authentication authentication) {
        people.persons().addName(actors.require(authentication), id, form.input());
        return page(id);
    }

    @PostMapping("/people/{id}/names/{nameId}")
    public String correctName(@PathVariable UUID id, @PathVariable UUID nameId, @RequestParam long version,
                              @ModelAttribute NameForm form, @RequestParam(required = false) String reason,
                              Authentication authentication) {
        people.persons().correctName(actors.require(authentication), id, nameId, version, form.input(), reason);
        return page(id);
    }

    /** {@code version} is the Person's: the preferred Name belongs to the Person. */
    @PostMapping("/people/{id}/names/{nameId}/prefer")
    public String prefer(@PathVariable UUID id, @PathVariable UUID nameId, @RequestParam long version, Authentication authentication) {
        people.persons().prefer(actors.require(authentication), id, version, nameId, null);
        return page(id);
    }

    @PostMapping("/people/{id}/names/{nameId}/delete")
    public String deleteName(@PathVariable UUID id, @PathVariable UUID nameId, @RequestParam long version,
                             @RequestParam(required = false) String reason, Authentication authentication) {
        people.persons().deleteName(actors.require(authentication), id, nameId, version, reason);
        return page(id);
    }

    @PostMapping("/people/{id}/names/{nameId}/restore")
    public String restoreName(@PathVariable UUID id, @PathVariable UUID nameId, @RequestParam long version,
                              Authentication authentication) {
        people.persons().restoreName(actors.require(authentication), id, nameId, version, null);
        return page(id);
    }

    // ---- relationships ---------------------------------------------------------------------------

    /** {@code role} is "A:TYPE" or "B:TYPE": what the other Person is to this one, as the form offers it. */
    @PostMapping("/people/{id}/relationships")
    public String addRelationship(@PathVariable UUID id, @RequestParam String role, @RequestParam String other,
                                  @ModelAttribute RelationshipForm form, Authentication authentication) {
        Actor actor = actors.require(authentication);
        if (!role.startsWith("A:") && !role.startsWith("B:")) {
            throw new RuleViolationException("The kind of relationship is needed.");
        }
        UUID otherId = people.persons().getByFriendlyId(actor, other).personId();
        boolean otherIsA = role.startsWith("A:");
        people.relationships().create(actor, role.substring(2), otherIsA ? otherId : id, otherIsA ? id : otherId, form.details());
        return page(id);
    }

    @PostMapping("/people/{id}/relationships/{relationshipId}")
    public String correctRelationship(@PathVariable UUID id, @PathVariable UUID relationshipId, @RequestParam long version,
                                      @ModelAttribute RelationshipForm form, @RequestParam(required = false) String reason,
                                      Authentication authentication) {
        Actor actor = actors.require(authentication);
        requireOf(actor, id, relationshipId);
        people.relationships().correct(actor, relationshipId, version, form.details(), reason);
        return page(id);
    }

    @PostMapping("/people/{id}/relationships/{relationshipId}/withdraw")
    public String withdraw(@PathVariable UUID id, @PathVariable UUID relationshipId, @RequestParam long version,
                           @RequestParam(required = false) String reason, Authentication authentication) {
        Actor actor = actors.require(authentication);
        requireOf(actor, id, relationshipId);
        people.relationships().withdraw(actor, relationshipId, version, reason);
        return page(id);
    }

    private PersonRelationship requireOf(Actor actor, UUID personId, UUID relationshipId) {
        PersonRelationship r = people.relationships().get(actor, relationshipId);
        if (!r.personAId().equals(personId) && !r.personBId().equals(personId)) {
            throw new NotFoundException("The relationship");
        }
        return r;
    }

    // ---- identity decisions ----------------------------------------------------------------------

    @PostMapping("/people/{id}/identity")
    public String openIdentity(@PathVariable UUID id, @RequestParam String other, @RequestParam String decision,
                               @RequestParam(required = false) String rationale, Authentication authentication) {
        Actor actor = actors.require(authentication);
        UUID otherId = people.persons().getByFriendlyId(actor, other).personId();
        switch (decision) {
            case "propose" -> people.identity().propose(actor, id, otherId, rationale);
            case "same" -> people.identity().decideSame(actor, id, otherId, rationale);
            default -> throw new RuleViolationException("The decision is needed.");
        }
        return page(id);
    }

    @PostMapping("/people/{id}/identity/{proposalId}")
    public String decideIdentity(@PathVariable UUID id, @PathVariable UUID proposalId, @RequestParam long version,
                                 @RequestParam String decision, @RequestParam(required = false) String rationale,
                                 Authentication authentication) {
        Actor actor = actors.require(authentication);
        IdentityProposal p = people.identity().get(actor, proposalId);
        if (!p.personLowId().equals(id) && !p.personHighId().equals(id)) {
            throw new NotFoundException("The identity decision");
        }
        switch (decision) {
            case "resolve" -> people.identity().resolve(actor, proposalId, version, rationale);
            case "reject" -> people.identity().reject(actor, proposalId, version, rationale);
            default -> throw new RuleViolationException("The decision is needed.");
        }
        return page(id);
    }

    // ---- dates -----------------------------------------------------------------------------------

    @GetMapping("/people/{id}/names/{nameId}/dates/{which}")
    public String nameDate(@PathVariable UUID id, @PathVariable UUID nameId, @PathVariable NameDate which, Model model,
                           Authentication authentication) {
        Actor actor = actors.require(authentication);
        NameView n = people.persons().names(actor, id).stream().filter(v -> v.name().personNameId().equals(nameId)).findFirst()
                .orElseThrow(() -> new NotFoundException("The Name"));
        return date(actor, id, which == NameDate.VALID_FROM ? n.name().validFrom() : n.name().validTo(), n.name().version(),
                "Name \"" + n.name().nameAsWritten() + "\", " + (which == NameDate.VALID_FROM ? "used from" : "used until"),
                "/people/" + id + "/names/" + nameId + "/dates/" + which, model);
    }

    @PostMapping("/people/{id}/names/{nameId}/dates/{which}")
    public String interpretNameDate(@PathVariable UUID id, @PathVariable UUID nameId, @PathVariable NameDate which,
                                    @RequestParam long version, @RequestParam String action,
                                    @ModelAttribute DateFields fields, Authentication authentication) {
        people.persons().interpretNameDate(actors.require(authentication), id, nameId, version, which, fields.reading(action),
                fields.origin());
        return page(id);
    }

    @GetMapping("/people/{id}/relationships/{relationshipId}/dates/{which}")
    public String relationshipDate(@PathVariable UUID id, @PathVariable UUID relationshipId, @PathVariable PeriodDate which,
                                   Model model, Authentication authentication) {
        Actor actor = actors.require(authentication);
        PersonRelationship r = requireOf(actor, id, relationshipId);
        return date(actor, id, which == PeriodDate.START ? r.periodStart() : r.periodEnd(), r.version(),
                "Relationship period, " + (which == PeriodDate.START ? "start" : "end"),
                "/people/" + id + "/relationships/" + relationshipId + "/dates/" + which, model);
    }

    @PostMapping("/people/{id}/relationships/{relationshipId}/dates/{which}")
    public String interpretRelationshipDate(@PathVariable UUID id, @PathVariable UUID relationshipId,
                                            @PathVariable PeriodDate which, @RequestParam long version,
                                            @RequestParam String action, @ModelAttribute DateFields fields,
                                            Authentication authentication) {
        Actor actor = actors.require(authentication);
        requireOf(actor, id, relationshipId);
        people.relationships().interpretDate(actor, relationshipId, version, which, fields.reading(action), fields.origin());
        return page(id);
    }

    /** The structured editor's fields; an unticked box is not sent at all. {@code proposed} says that the form was filled from the parser's reading. */
    public record DateFields(DateForm form, CalendarSystem calendar, YearStart yearStart, Boolean proposed,
                             Integer year1, Integer dual1, Integer month1, Integer day1, DateModifier modifier1, Boolean uncertain1,
                             Integer year2, Integer dual2, Integer month2, Integer day2, DateModifier modifier2, Boolean uncertain2) {

        /** Fields that the form does not use are refused when filled, not dropped: nothing entered is lost silently. */
        DateInterpretation reading(String action) {
            if (action.equals("clear")) {
                return null;
            }
            if (!action.equals("confirm") || form == null || form == DateForm.NOT_INTERPRETED) {
                throw new RuleViolationException("Choose how the date is to be read.");
            }
            PointForm first = new PointForm(year1, dual1, month1, day1, modifier1, Boolean.TRUE.equals(uncertain1));
            PointForm second = new PointForm(year2, dual2, month2, day2, modifier2, Boolean.TRUE.equals(uncertain2));
            return new DateInterpretation(form, calendar == null ? CalendarSystem.UNSPECIFIED : calendar,
                    yearStart == null ? YearStart.UNSPECIFIED : yearStart, used(first, form.hasFirstPoint()) ? first.point() : null,
                    used(second, form.hasSecondPoint()) ? second.point() : null);
        }

        private static boolean used(PointForm p, boolean wanted) {
            return wanted || p.year() != null || p.dualYear() != null || p.month() != null || p.day() != null || p.uncertain()
                    || p.modifier() != null && p.modifier() != DateModifier.EXACT;
        }

        InterpretationOrigin origin() {
            return Boolean.TRUE.equals(proposed) ? InterpretationOrigin.PARSER_CONFIRMED : InterpretationOrigin.RESEARCHER;
        }
    }

    private String date(Actor actor, UUID personId, StoredHistoricalDate d, long version, String title, String path, Model model) {
        AccessPolicy.require(actor, Permission.EDIT_RECORDS);
        if (d == null) {
            throw new NotFoundException("The date");
        }
        boolean confirmed = d.interpretedExpression() != null && !d.interpretationStale();
        DateInterpretation proposal = confirmed ? null : DateExpressionParser.propose(d.expression()).orElse(null);
        DateInterpretation shown = proposal != null ? proposal : d.interpretation();
        model.addAttribute("p", people.persons().get(actor, personId));
        model.addAttribute("title", title);
        model.addAttribute("d", DateView.of(d, path));
        model.addAttribute("version", version);
        model.addAttribute("proposal", proposal == null ? null : DateWords.describe(proposal));
        model.addAttribute("i", shown);
        model.addAttribute("coverage", DateWords.coverage(shown));
        model.addAttribute("narrower", DateWords.ifConventionsWereStated(shown));
        model.addAttribute("first", PointForm.of(shown.first()));
        model.addAttribute("second", PointForm.of(shown.second()));
        return "date";
    }

    private static String page(UUID personId) {
        return "redirect:/people/" + personId;
    }

    // ---- relationship types ----------------------------------------------------------------------

    @PostMapping("/relationship-types")
    public String addType(@RequestParam String code, @RequestParam String label, @RequestParam(required = false) String inverseLabel,
                          @RequestParam(defaultValue = "false") boolean directed, @RequestParam RelationshipType.Category category,
                          @RequestParam(required = false) String description, Authentication authentication) {
        people.relationshipTypes().add(actors.require(authentication), code, label, inverseLabel, directed, category, description);
        return "redirect:/vocabularies";
    }

    @PostMapping("/relationship-types/{code}")
    public String correctType(@PathVariable String code, @RequestParam long version, @RequestParam String label,
                              @RequestParam(required = false) String inverseLabel, @RequestParam(required = false) String description,
                              @RequestParam(defaultValue = "false") boolean retired, Authentication authentication) {
        people.relationshipTypes().correct(actors.require(authentication), code, version, label, inverseLabel, description, retired);
        return "redirect:/vocabularies";
    }
}
