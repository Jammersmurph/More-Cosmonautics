package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.Optional;

/** Projects a real universe displacement without changing the hologram's native scale. */
public final class RouteGeometry {
    private RouteGeometry() {}

    public record Guide(double x, double y, double z, boolean offChart) {}

    /** Visual departure cue only; never fed back into ship course/alignment or navigation physics. */
    public static Optional<Guide> forCourse(boolean deepSpace, boolean otherPlanet, double dx, double dy, double dz,
            double metersPerBlock, double chartRadius) {
        if (!Double.isFinite(metersPerBlock) || metersPerBlock <= 0
                || !Double.isFinite(chartRadius) || chartRadius <= 0) return Optional.empty();
        if (!deepSpace && otherPlanet) return Optional.of(new Guide(0, chartRadius * 0.94, 0, true));
        return project(dx, dy, dz, metersPerBlock, chartRadius);
    }

    public static Optional<Guide> project(double dx, double dy, double dz,
            double metersPerBlock, double chartRadius) {
        if (!Double.isFinite(metersPerBlock) || metersPerBlock <= 0
                || !Double.isFinite(chartRadius) || chartRadius <= 0) {
            return Optional.empty();
        }
        double x = dx / metersPerBlock;
        double y = dy / metersPerBlock;
        double z = dz / metersPerBlock;
        double distance = Math.hypot(Math.hypot(x, y), z);
        if (!Double.isFinite(distance) || distance < 1e-8) {
            return Optional.empty();
        }
        double limit = chartRadius * 0.94;
        boolean offChart = distance > limit;
        double factor = offChart ? limit / distance : 1;
        return Optional.of(new Guide(x * factor, y * factor, z * factor, offChart));
    }
}
