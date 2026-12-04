package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Engine impulse scaling, not a velocity multiplier, speed cap, or player movement model. */
public final class ShipThrustRules {
    public static final double MAX_MULTIPLIER = 1000;

    private ShipThrustRules() {}

    public static boolean isRcs(String blockPath) {
        return blockPath != null && (blockPath.equals("rcs_thruster") || blockPath.endsWith("_rcs_thruster"));
    }

    public static double multiplier(String dimension, boolean serverSide, boolean rcs, double configured) {
        if (!serverSide || rcs || !SpaceRules.isDeepSpace(dimension) || !Double.isFinite(configured)) return 1;
        return Math.max(1, Math.min(MAX_MULTIPLIER, configured));
    }

    /** Never mutate native force samples, cached vectors, application points, or engine settings. */
    public static Vector3dc scale(Vector3dc impulse, double multiplier) {
        if (multiplier == 1 || !Double.isFinite(multiplier) || multiplier < 1) return impulse;
        Vector3d result = new Vector3d(impulse).mul(Math.min(MAX_MULTIPLIER, multiplier));
        return result.isFinite() ? result : impulse;
    }
}
