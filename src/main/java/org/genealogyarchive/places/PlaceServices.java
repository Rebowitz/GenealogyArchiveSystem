package org.genealogyarchive.places;

/** The Phase 4 place services, assembled once and shared by web and command line. */
public record PlaceServices(PlaceContext context, PlaceService places, JurisdictionService jurisdictions,
                            PlaceTypeService placeTypes) {

    public static PlaceServices create(PlaceContext ctx) {
        return new PlaceServices(ctx, new PlaceService(ctx), new JurisdictionService(ctx), new PlaceTypeService(ctx));
    }
}
