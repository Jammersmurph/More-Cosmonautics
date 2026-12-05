package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;

/** Explicit ship braking assist, not natural drag, steering, or a player/global speed cap. */
public final class OffCourseBrake {
    public static final double MAX_ERROR_DEGREES = 15;
    public static final double FADE_START_DEGREES = 10;
    public static final double MAX_CONFIGURED_LIMIT = 10_000;
    private OffCourseBrake() {}

    public static boolean offCourse(double angle) {
        return Double.isFinite(angle) && angle > MAX_ERROR_DEGREES + 1e-8;
    }

    /** Retire added displacement smoothly before the hard braking cone, without changing thrust. */
    public static double boostWeight(double angle) {
        if (!Double.isFinite(angle)) return 0;
        double t = Math.max(0, Math.min(1, (MAX_ERROR_DEGREES - angle)
                / (MAX_ERROR_DEGREES - FADE_START_DEGREES)));
        return t * t * (3 - 2 * t);
    }

    public static Vector limit(Vector cruise, double maximum) {
        double speed = cruise.length();
        if (!cruise.finite() || !Double.isFinite(speed) || !Double.isFinite(maximum)
                || maximum <= 0 || speed <= maximum) return cruise;
        return cruise.multiply(maximum / speed);
    }
}
