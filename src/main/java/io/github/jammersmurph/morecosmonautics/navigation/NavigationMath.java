package io.github.jammersmurph.morecosmonautics.navigation;

/** Immutable navigation math. No travel mapping, limits, force changes or native state writes. */
public final class NavigationMath {
    private NavigationMath() {}

    public record Vector(double x, double y, double z) {
        public static final Vector ZERO = new Vector(0, 0, 0);
        public Vector subtract(Vector other) { return new Vector(x - other.x, y - other.y, z - other.z); }
        public Vector multiply(double factor) { return new Vector(x * factor, y * factor, z * factor); }
        public double length() { return Math.hypot(Math.hypot(x, y), z); }
        public boolean finite() { return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z); }
    }
}
