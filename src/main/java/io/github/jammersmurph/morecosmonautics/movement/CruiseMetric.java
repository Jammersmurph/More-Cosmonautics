package io.github.jammersmurph.morecosmonautics.movement;

/** Empty-space traversal mapping. Neither forces, native velocities nor simulation clocks are scaled. */
public final class CruiseMetric {
    public static final int MAX_FACTOR = 1000;
    public static final double APPROACH_TAPER_METERS = 100_000;

    private CruiseMetric() {}

    public record Vector(double x, double y, double z) {
        public static final Vector ZERO = new Vector(0, 0, 0);
        public Vector add(Vector v) { return new Vector(x + v.x, y + v.y, z + v.z); }
        public Vector subtract(Vector v) { return new Vector(x - v.x, y - v.y, z - v.z); }
        public Vector multiply(double s) { return new Vector(x * s, y * s, z * s); }
        public double length() { return Math.hypot(Math.hypot(x, y), z); }
        public boolean finite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }
    }

    public static int clamp(int factor) { return Math.max(1, Math.min(MAX_FACTOR, factor)); }

    /** Smoothly retire the added travel over the final 100 km outside the target guard. */
    public static double approachWeight(double protectedGap) {
        if (!Double.isFinite(protectedGap) || protectedGap <= 0) return 0;
        double t = Math.min(1, protectedGap / APPROACH_TAPER_METERS);
        return t * t * (3 - 2 * t);
    }

    /** Inherited planetary orbital motion is background motion, not a free 1000x engine boost. */
    public static Vector extra(Vector velocity, Vector background, double seconds, int factor) {
        if (!velocity.finite() || !background.finite() || !Double.isFinite(seconds) || seconds <= 0) return Vector.ZERO;
        Vector result = velocity.subtract(background).multiply(seconds * (clamp(factor) - 1));
        return result.finite() ? result : Vector.ZERO;
    }

    /** First contact of the entire segment, even if BOTH endpoints are outside the body. */
    public static double sphereEntry(Vector start, Vector delta, double radius) {
        if (!valid(start, delta, radius)) return 0;
        if (start.length() <= radius) return 0;
        double length = delta.length();
        if (length == 0) return 1;
        Vector u = delta.multiply(1 / length);
        double along = start.x * u.x + start.y * u.y + start.z * u.z;
        if (along >= 0) return 1;
        double perpendicular = new Vector(start.y * u.z - start.z * u.y,
                start.z * u.x - start.x * u.z, start.x * u.y - start.y * u.x).length();
        if (perpendicular > radius) return 1;
        double entry = -along - Math.sqrt(Math.max(0, (radius - perpendicular) * (radius + perpendicular)));
        return entry >= 0 && entry <= length ? entry / length : 1;
    }

    /** Expanded rotating cube; conservative at corners so its native rounded reentry shell is enclosed. */
    public static double boxEntry(Vector start, Vector delta, double halfSize) {
        if (!valid(start, delta, halfSize)) return 0;
        double[] p = {start.x, start.y, start.z}, d = {delta.x, delta.y, delta.z};
        double enter = 0, exit = 1;
        for (int i = 0; i < 3; i++) {
            if (d[i] == 0) {
                if (Math.abs(p[i]) > halfSize) return 1;
                continue;
            }
            double a = (-halfSize - p[i]) / d[i], b = (halfSize - p[i]) / d[i];
            enter = Math.max(enter, Math.min(a, b));
            exit = Math.min(exit, Math.max(a, b));
            if (enter > exit) return 1;
        }
        return enter >= 0 && enter <= 1 ? enter : 1;
    }

    public static Vector clip(Vector delta, double entry) {
        if (!delta.finite() || !Double.isFinite(entry) || entry <= 0) return Vector.ZERO;
        // Leave one navigation metre outside the guard; native movement handles the approach after that.
        double length = delta.length();
        return entry >= 1 ? delta : length > 0
                ? delta.multiply(Math.max(0, entry - 1 / length)) : Vector.ZERO;
    }

    private static boolean valid(Vector start, Vector delta, double radius) {
        return start.finite() && delta.finite() && Double.isFinite(delta.length())
                && Double.isFinite(radius) && radius > 0;
    }
}
