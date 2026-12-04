package io.github.jammersmurph.morecosmonautics.navigation;

/** Native automatic surface shutdown is not a user's explicit HUD preference. */
public final class HelmetHudRules {
    private HelmetHudRules() {}

    public static boolean enabled(boolean nativeEnabled, boolean explicitlyDisabled,
            boolean hasTarget, boolean helmetInDeepSpace) {
        return !explicitlyDisabled && (nativeEnabled || hasTarget && helmetInDeepSpace);
    }
}
