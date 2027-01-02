package org.genealogyarchive.web;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.history.ChangeRecord;
import org.genealogyarchive.history.HistoryService;
import org.genealogyarchive.people.ProvenanceInput;
import org.genealogyarchive.places.JurisdictionBasis;
import org.genealogyarchive.places.JurisdictionKind;
import org.genealogyarchive.places.JurisdictionLink;
import org.genealogyarchive.places.JurisdictionService.Details;
import org.genealogyarchive.places.JurisdictionService.LinkDate;
import org.genealogyarchive.places.JurisdictionService.LinkView;
import org.genealogyarchive.places.JurisdictionService.LinksView;
import org.genealogyarchive.places.Place;
import org.genealogyarchive.places.PlaceService.NameDate;
import org.genealogyarchive.places.PlaceService.NameInput;
import org.genealogyarchive.places.PlaceService.NameView;
import org.genealogyarchive.places.PlaceService.PlaceInput;
import org.genealogyarchive.places.PlaceServices;
import org.genealogyarchive.places.PlaceType;
import org.genealogyarchive.records.RecordsServices;
import org.genealogyarchive.records.Vocabulary;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.web.DatePages.DateFields;
import org.genealogyarchive.web.DatePages.DateView;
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
import java.util.stream.Stream;

/**
 * Places, their Names and the jurisdictions they lay within, in the browser (plan s.7, items 4, 7 and 8). Each view is built
 * from the services' actor-filtered results. Where a Place is mentioned belongs to Mentions (WP4).
 */
@Controller
public class PlacesController {

    private final PlaceServices places;
    private final RecordsServices records;
    private final HistoryService history;
    private final WebActors actors;

    public PlacesController(PlaceServices places, RecordsServices records, HistoryService history, WebActors actors) {
        this.places = places;
        this.records = records;
        this.history = history;
        this.actors = actors;
    }

    /** What is known about a Place as its form sends it. */
    public record PlaceForm(String placeType, String approximateLocation, String latitude, String longitude,
                            String precisionNote, String note) {

        PlaceInput input() {
            return new PlaceInput(placeType, approximateLocation, latitude, longitude, precisionNote, note);
        }
    }

    /** A Name as its form sends it. */
    public record PlaceNameForm(String nameAsWritten, String nameType, String validFrom, String validTo, String record,
                                String citation, String nameNote) {

        NameInput input() {
            return new NameInput(nameAsWritten, nameType, validFrom, validTo, new ProvenanceInput(record, citation, nameNote));
        }

        boolean blank() {
            return Stream.of(nameAsWritten, nameType, validFrom, validTo, record, citation, nameNote)
                    .allMatch(s -> s == null || s.isBlank());
        }
    }

    public record LinkForm(JurisdictionKind kind, JurisdictionBasis basis, String validFrom, String validTo, String record,
                           String citation, String note) {

        Details details() {
            return new Details(kind, basis, validFrom, validTo, new ProvenanceInput(record, citation, note));
        }
    }

    public record NameLine(NameView view, DateView from, DateView to) {
    }

    public record LinkLine(LinkView view, DateView from, DateView to) {
    }

    // ---- Places ----------------------------------------------------------------------------------

    @GetMapping("/places")
    public String list(@RequestParam(required = false) String name, @RequestParam(required = false) PlaceType.Category category,
                       @RequestParam(defaultValue = "false") boolean deleted, Model model, Authentication authentication) {
        Actor actor = actors.require(authentication);
        boolean canEdit = AccessPolicy.allows(actor, Permission.EDIT_RECORDS);
        model.addAttribute("places", places.places().list(actor, name, category, deleted, 500));
        model.addAttribute("name", name);
        model.addAttribute("category", category);
        model.addAttribute("categories", PlaceType.Category.values());
        model.addAttribute("showingDeleted", deleted && canEdit);
        model.addAttribute("canEdit", canEdit);
        model.addAttribute("activeNameTypes", records.vocabularies().active(actor, Vocabulary.PLACE_NAME_TYPE));
        model.addAttribute("activeTypes", places.placeTypes().active(actor));
        return "places";
    }

    /** Everything is optional, the type and the Name included. */
    @PostMapping("/places")
    public String create(@ModelAttribute PlaceForm place, @ModelAttribute PlaceNameForm name, Authentication authentication) {
        return page(places.places().create(actors.require(authentication), place.input(), name.blank() ? null : name.input()).placeId());
    }

    @GetMapping("/places/find")
    public String find(@RequestParam String id, Authentication authentication) {
        return page(places.places().getByFriendlyId(actors.require(authentication), id).placeId());
    }

    @GetMapping("/places/{id}")
    public String detail(@PathVariable UUID id, @RequestParam(required = false) String find, Model model,
                         Authentication authentication) {
        Actor actor = actors.require(authentication);
        Place place = places.places().get(actor, id);
        LinksView links = places.jurisdictions().ofPlace(actor, id);
        boolean mayEdit = AccessPolicy.allows(actor, Permission.EDIT_RECORDS);
        model.addAttribute("p", place);
        model.addAttribute("type", places.placeTypes().all(actor).stream().filter(t -> t.code().equals(place.typeCode())).findFirst()
                .orElse(null));
        model.addAttribute("names", places.places().names(actor, id).stream().map(n -> new NameLine(n,
                DateView.of(n.name().validFrom(), namePath(id, n.name().placeNameId(), NameDate.VALID_FROM)),
                DateView.of(n.name().validTo(), namePath(id, n.name().placeNameId(), NameDate.VALID_TO)))).toList());
        model.addAttribute("within", lines(id, links.within()));
        model.addAttribute("contains", lines(id, links.contains()));
        model.addAttribute("cycles", places.jurisdictions().cycles(actor, id));
        model.addAttribute("activeNameTypes", records.vocabularies().active(actor, Vocabulary.PLACE_NAME_TYPE));
        model.addAttribute("nameTypeLabels", records.vocabularies().labels(actor, Vocabulary.PLACE_NAME_TYPE));
        model.addAttribute("activeTypes", places.placeTypes().active(actor));
        model.addAttribute("kinds", JurisdictionKind.values());
        model.addAttribute("bases", JurisdictionBasis.values());
        model.addAttribute("canEdit", mayEdit && !place.deleted());
        model.addAttribute("canLifecycle", mayEdit);
        // Looking up the other Place of a link: by Name, in alphabetical order, nothing suggested.
        model.addAttribute("find", find);
        model.addAttribute("matches", find == null || find.isBlank() ? List.of() : places.places().list(actor, find, null, false, 50)
                .stream().filter(x -> !x.place().placeId().equals(id)).toList());
        // The links to what lies within this Place have their history on those Places' pages.
        List<ChangeRecord> changes = new ArrayList<>(places.places().history(actor, id, history));
        for (LinkView l : links.within()) {
            changes.addAll(places.jurisdictions().history(actor, l.link().linkId(), history));
        }
        changes.sort(Comparator.comparing(ChangeRecord::occurredAt));
        model.addAttribute("history", changes);
        return "place";
    }

    private static List<LinkLine> lines(UUID id, List<LinkView> links) {
        return links.stream().map(l -> new LinkLine(l,
                DateView.of(l.link().validFrom(), linkPath(id, l.link().linkId(), LinkDate.VALID_FROM)),
                DateView.of(l.link().validTo(), linkPath(id, l.link().linkId(), LinkDate.VALID_TO)))).toList();
    }

    private static String namePath(UUID id, UUID nameId, NameDate which) {
        return "/places/" + id + "/names/" + nameId + "/dates/" + which;
    }

    private static String linkPath(UUID id, UUID linkId, LinkDate which) {
        return "/places/" + id + "/jurisdictions/" + linkId + "/dates/" + which;
    }

    @PostMapping("/places/{id}")
    public String correct(@PathVariable UUID id, @RequestParam long version, @ModelAttribute PlaceForm form,
                          @RequestParam(required = false) String reason, Authentication authentication) {
        places.places().correct(actors.require(authentication), id, version, form.input(), reason);
        return page(id);
    }

    @PostMapping("/places/{id}/delete")
    public String delete(@PathVariable UUID id, @RequestParam long version, @RequestParam(required = false) String reason,
                         Authentication authentication) {
        places.places().delete(actors.require(authentication), id, version, reason);
        return page(id);
    }

    @PostMapping("/places/{id}/restore")
    public String restore(@PathVariable UUID id, @RequestParam long version, @RequestParam(required = false) String reason,
                          Authentication authentication) {
        places.places().restore(actors.require(authentication), id, version, reason);
        return page(id);
    }

    // ---- Names -----------------------------------------------------------------------------------

    @PostMapping("/places/{id}/names")
    public String addName(@PathVariable UUID id, @ModelAttribute PlaceNameForm form, Authentication authentication) {
        places.places().addName(actors.require(authentication), id, form.input());
        return page(id);
    }

    @PostMapping("/places/{id}/names/{nameId}")
    public String correctName(@PathVariable UUID id, @PathVariable UUID nameId, @RequestParam long version,
                              @ModelAttribute PlaceNameForm form, @RequestParam(required = false) String reason,
                              Authentication authentication) {
        places.places().correctName(actors.require(authentication), id, nameId, version, form.input(), reason);
        return page(id);
    }

    /** {@code version} is the Place's: the preferred Name belongs to the Place. */
    @PostMapping("/places/{id}/names/{nameId}/prefer")
    public String prefer(@PathVariable UUID id, @PathVariable UUID nameId, @RequestParam long version, Authentication authentication) {
        places.places().prefer(actors.require(authentication), id, version, nameId, null);
        return page(id);
    }

    @PostMapping("/places/{id}/names/{nameId}/delete")
    public String deleteName(@PathVariable UUID id, @PathVariable UUID nameId, @RequestParam long version,
                             @RequestParam(required = false) String reason, Authentication authentication) {
        places.places().deleteName(actors.require(authentication), id, nameId, version, reason);
        return page(id);
    }

    @PostMapping("/places/{id}/names/{nameId}/restore")
    public String restoreName(@PathVariable UUID id, @PathVariable UUID nameId, @RequestParam long version,
                              Authentication authentication) {
        places.places().restoreName(actors.require(authentication), id, nameId, version, null);
        return page(id);
    }

    @GetMapping("/places/{id}/names/{nameId}/dates/{which}")
    public String nameDate(@PathVariable UUID id, @PathVariable UUID nameId, @PathVariable NameDate which, Model model,
                           Authentication authentication) {
        Actor actor = actors.require(authentication);
        NameView n = places.places().names(actor, id).stream().filter(v -> v.name().placeNameId().equals(nameId)).findFirst()
                .orElseThrow(() -> new NotFoundException("The Name"));
        return DatePages.show(actor, which == NameDate.VALID_FROM ? n.name().validFrom() : n.name().validTo(), n.name().version(),
                "/places/" + id, places.places().get(actor, id).label(),
                "Name \"" + n.name().nameAsWritten() + "\", " + (which == NameDate.VALID_FROM ? "used from" : "used until"),
                namePath(id, nameId, which), model);
    }

    @PostMapping("/places/{id}/names/{nameId}/dates/{which}")
    public String interpretNameDate(@PathVariable UUID id, @PathVariable UUID nameId, @PathVariable NameDate which,
                                    @RequestParam long version, @RequestParam String action,
                                    @ModelAttribute DateFields fields, Authentication authentication) {
        places.places().interpretNameDate(actors.require(authentication), id, nameId, version, which, fields.reading(action),
                fields.origin());
        return page(id);
    }

    // ---- jurisdiction links ----------------------------------------------------------------------

    /** This Place lies within {@code other}. */
    @PostMapping("/places/{id}/jurisdictions")
    public String addLink(@PathVariable UUID id, @RequestParam String other, @ModelAttribute LinkForm form,
                          Authentication authentication) {
        Actor actor = actors.require(authentication);
        places.jurisdictions().create(actor, id, places.places().getByFriendlyId(actor, other).placeId(), form.details());
        return page(id);
    }

    @PostMapping("/places/{id}/jurisdictions/{linkId}")
    public String correctLink(@PathVariable UUID id, @PathVariable UUID linkId, @RequestParam long version,
                              @ModelAttribute LinkForm form, @RequestParam(required = false) String reason,
                              Authentication authentication) {
        Actor actor = actors.require(authentication);
        requireOf(actor, id, linkId);
        places.jurisdictions().correct(actor, linkId, version, form.details(), reason);
        return page(id);
    }

    @PostMapping("/places/{id}/jurisdictions/{linkId}/withdraw")
    public String withdrawLink(@PathVariable UUID id, @PathVariable UUID linkId, @RequestParam long version,
                               @RequestParam(required = false) String reason, Authentication authentication) {
        Actor actor = actors.require(authentication);
        requireOf(actor, id, linkId);
        places.jurisdictions().withdraw(actor, linkId, version, reason);
        return page(id);
    }

    @GetMapping("/places/{id}/jurisdictions/{linkId}/dates/{which}")
    public String linkDate(@PathVariable UUID id, @PathVariable UUID linkId, @PathVariable LinkDate which, Model model,
                           Authentication authentication) {
        Actor actor = actors.require(authentication);
        JurisdictionLink l = requireOf(actor, id, linkId);
        return DatePages.show(actor, which == LinkDate.VALID_FROM ? l.validFrom() : l.validTo(), l.version(), "/places/" + id,
                places.places().get(actor, id).label(), "within " + places.places().get(actor, l.jurisdictionPlaceId()).label()
                        + ", " + (which == LinkDate.VALID_FROM ? "from" : "until"), linkPath(id, linkId, which), model);
    }

    @PostMapping("/places/{id}/jurisdictions/{linkId}/dates/{which}")
    public String interpretLinkDate(@PathVariable UUID id, @PathVariable UUID linkId, @PathVariable LinkDate which,
                                    @RequestParam long version, @RequestParam String action,
                                    @ModelAttribute DateFields fields, Authentication authentication) {
        Actor actor = actors.require(authentication);
        requireOf(actor, id, linkId);
        places.jurisdictions().interpretDate(actor, linkId, version, which, fields.reading(action), fields.origin());
        return page(id);
    }

    /** A link is changed from the page of the Place that lies within the other. */
    private JurisdictionLink requireOf(Actor actor, UUID placeId, UUID linkId) {
        JurisdictionLink l = places.jurisdictions().get(actor, linkId);
        if (!l.placeId().equals(placeId)) {
            throw new NotFoundException("The jurisdiction link");
        }
        return l;
    }

    private static String page(UUID placeId) {
        return "redirect:/places/" + placeId;
    }

    // ---- place types -----------------------------------------------------------------------------

    @PostMapping("/place-types")
    public String addType(@RequestParam String code, @RequestParam String label, @RequestParam PlaceType.Category category,
                          @RequestParam(required = false) String description, Authentication authentication) {
        places.placeTypes().add(actors.require(authentication), code, label, category, description);
        return "redirect:/vocabularies";
    }

    @PostMapping("/place-types/{code}")
    public String correctType(@PathVariable String code, @RequestParam long version, @RequestParam String label,
                              @RequestParam(required = false) String description,
                              @RequestParam(defaultValue = "false") boolean retired, Authentication authentication) {
        places.placeTypes().correct(actors.require(authentication), code, version, label, description, retired);
        return "redirect:/vocabularies";
    }
}
