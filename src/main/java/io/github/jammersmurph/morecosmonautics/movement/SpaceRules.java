package io.github.jammersmurph.morecosmonautics.movement;

public final class SpaceRules {
    private SpaceRules() {}

    public static boolean isDeepSpace(String dimension) {
        // Deliberately not a height check or a generic path/namespace match.
        return "rocketnautics:deep_space".equals(dimension);
    }
}
