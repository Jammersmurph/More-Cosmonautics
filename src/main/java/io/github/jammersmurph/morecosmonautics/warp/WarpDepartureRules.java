package io.github.jammersmurph.morecosmonautics.warp;

import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;

/** Departure only: destination dimension, location and saved-point age are irrelevant. */
public final class WarpDepartureRules {
    private WarpDepartureRules() {}

    public static boolean canDepart(String sourceDimension) {
        return SpaceRules.isDeepSpace(sourceDimension);
    }
}
