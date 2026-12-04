package io.github.jammersmurph.morecosmonautics.movement;

/** Metres/blocks beyond the existing reentry shell, not kilometres or a center radius. */
public final class PlanetGravityRange {
    public static final double EXTRA_RANGE = 10_000;

    private PlanetGravityRange() {}

    /**
     * Same surface-distance geometry as native reentry, including rounded cube edges/corners.
     * Does not change the planet's gravity parameter, radius, or transition height.
     */
    public static boolean contains(double x, double y, double z, double radius,
            double transitionHeight, boolean sphere) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Double.isFinite(radius) || radius <= 0
                || !Double.isFinite(transitionHeight) || transitionHeight < 0) {
            throw new IllegalArgumentException("Invalid planetary gravity bounds");
        }
        double height;
        if (sphere) {
            height = Math.max(0, Math.hypot(Math.hypot(x, y), z) - radius);
        } else {
            double dx = Math.max(0, Math.abs(x) - radius);
            double dy = Math.max(0, Math.abs(y) - radius);
            double dz = Math.max(0, Math.abs(z) - radius);
            height = Math.hypot(Math.hypot(dx, dy), dz);
        }
        return height <= transitionHeight + EXTRA_RANGE;
    }
}
