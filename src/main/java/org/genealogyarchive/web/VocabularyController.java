package org.genealogyarchive.web;

import org.genealogyarchive.access.AccessPolicy;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.people.PeopleServices;
import org.genealogyarchive.people.RelationshipType;
import org.genealogyarchive.places.PlaceServices;
import org.genealogyarchive.places.PlaceType;
import org.genealogyarchive.records.RecordsServices;
import org.genealogyarchive.records.Vocabulary;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Record classifications, Role types, Person name types, relationship types, Place name types and place types (D3-08, D4-11, D4-18): Administrators add, relabel and retire terms. Codes are permanent
 * and never deleted or reused; a retired term stays valid where it is used but is not offered for new use.
 */
@Controller
public class VocabularyController {

    private final RecordsServices records;
    private final PeopleServices people;
    private final PlaceServices places;
    private final WebActors actors;

    public VocabularyController(RecordsServices records, PeopleServices people, PlaceServices places, WebActors actors) {
        this.records = records;
        this.people = people;
        this.places = places;
        this.actors = actors;
    }

    @GetMapping("/vocabularies")
    public String list(Model model, Authentication authentication) {
        Actor actor = actors.require(authentication);
        AccessPolicy.require(actor, Permission.MANAGE_VOCABULARIES);
        model.addAttribute("classifications", records.vocabularies().terms(actor, Vocabulary.CLASSIFICATION));
        model.addAttribute("roles", records.vocabularies().terms(actor, Vocabulary.ROLE_TYPE));
        model.addAttribute("nameTypes", records.vocabularies().terms(actor, Vocabulary.PERSON_NAME_TYPE));
        model.addAttribute("relationshipTypes", people.relationshipTypes().all(actor));
        model.addAttribute("categories", RelationshipType.Category.values());
        model.addAttribute("placeNameTypes", records.vocabularies().terms(actor, Vocabulary.PLACE_NAME_TYPE));
        model.addAttribute("placeTypes", places.placeTypes().all(actor));
        model.addAttribute("placeCategories", PlaceType.Category.values());
        return "vocabularies";
    }

    @PostMapping("/vocabularies/{vocabulary}")
    public String add(@PathVariable Vocabulary vocabulary, @RequestParam String code, @RequestParam String label,
                      @RequestParam(required = false) String description, Authentication authentication) {
        records.vocabularies().add(actors.require(authentication), vocabulary, code, label, description);
        return "redirect:/vocabularies";
    }

    @PostMapping("/vocabularies/{vocabulary}/{code}")
    public String correct(@PathVariable Vocabulary vocabulary, @PathVariable String code, @RequestParam long version,
                          @RequestParam String label, @RequestParam(required = false) String description,
                          @RequestParam(defaultValue = "false") boolean retired, Authentication authentication) {
        records.vocabularies().correct(actors.require(authentication), vocabulary, code, version, label, description, retired);
        return "redirect:/vocabularies";
    }
}
