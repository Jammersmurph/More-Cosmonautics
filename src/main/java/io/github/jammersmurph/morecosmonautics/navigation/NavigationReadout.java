package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

/** Orbit-relative measurements; facing is deliberately not used as a proxy for velocity. */
public final class NavigationReadout {
    private NavigationReadout() {}

    public record Motion(double distanceMeters, double closingMetersPerSecond, double speedMetersPerSecond) {}

    public static Optional<Motion> measure(double dx, double dy, double dz,
            double vx, double vy, double vz, double targetVx, double targetVy, double targetVz, int timescale) {
        double distance = Math.hypot(Math.hypot(dx, dy), dz);
        double speed = Math.hypot(Math.hypot(vx, vy), vz) * Math.abs((double) timescale);
        if (!Double.isFinite(distance) || distance < 1e-8 || !Double.isFinite(speed)) return Optional.empty();
        // Positive = orbital distance to the target is decreasing, including target orbital motion.
        double closing = ((vx - targetVx) * (dx / distance)
                + (vy - targetVy) * (dy / distance) + (vz - targetVz) * (dz / distance)) * timescale;
        if (!Double.isFinite(closing)) return Optional.empty();
        return Optional.of(new Motion(distance, closing, speed));
    }

    public static String distance(double meters) {
        if (Math.abs(meters) >= 1e9) return String.format(Locale.ROOT, "%.2f million km", meters / 1e9);
        if (Math.abs(meters) >= 1000) return String.format(Locale.ROOT, "%.1f km", meters / 1000);
        return String.format(Locale.ROOT, "%.1f m", meters);
    }

    public static String speed(double metersPerSecond) {
        return Math.abs(metersPerSecond) >= 1000
                ? String.format(Locale.ROOT, "%.2f km/s", metersPerSecond / 1000)
                : String.format(Locale.ROOT, "%.1f m/s", metersPerSecond);
    }

    /** Instantaneous closing-speed estimate, not an intercept solution or braking plan. */
    public static OptionalDouble etaSeconds(double distance, double closingSpeed) {
        if (!Double.isFinite(distance) || distance < 0 || !Double.isFinite(closingSpeed)
                || closingSpeed <= 0.05) return OptionalDouble.empty();
        double seconds = distance / closingSpeed;
        return Double.isFinite(seconds) ? OptionalDouble.of(seconds) : OptionalDouble.empty();
    }

    public static String duration(double seconds) {
        if (!Double.isFinite(seconds) || seconds < 0) return "—";
        if (seconds < 1) return "<1 s";
        if (seconds < 60) return String.format(Locale.ROOT, "%.0f s", Math.ceil(seconds));
        if (seconds < 3600) return String.format(Locale.ROOT, "%.1f min", seconds / 60);
        if (seconds < 86400) return String.format(Locale.ROOT, "%.1f h", seconds / 3600);
        return String.format(Locale.ROOT, "%.1f d", seconds / 86400);
    }
}
