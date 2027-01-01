package org.genealogyarchive.people;

/** The Phase 4 people services, assembled once and shared by web and command line. */
public record PeopleServices(PeopleContext context, PersonService persons, RelationshipService relationships,
                             PersonIdentityService identity, RelationshipTypeService relationshipTypes) {

    public static PeopleServices create(PeopleContext ctx) {
        return new PeopleServices(ctx, new PersonService(ctx), new RelationshipService(ctx), new PersonIdentityService(ctx),
                new RelationshipTypeService(ctx));
    }
}
