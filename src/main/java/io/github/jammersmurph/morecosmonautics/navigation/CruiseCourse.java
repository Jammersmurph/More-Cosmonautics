package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import io.github.jammersmurph.morecosmonautics.movement.OffCourseBrake;
import java.util.Collection;

/** Ship-owned course consensus and travel-direction checks; never camera/heading based. */
public final class CruiseCourse {
    public static final String KEY = "morecosmonautics:cruise_course";
    private CruiseCourse() {}

    public record Consensus(String target, boolean conflict) {}

    /** An uncharted ship does not implicitly consent to another ship's plotted route. */
    public static Consensus consensus(Collection<String> targets, boolean unknownOccupants) {
        if (unknownOccupants) return new Consensus("", true);
        String common = null;
        for (String target : targets) {
            if (target == null) return new Consensus("", true);
            if (common != null && !common.equals(target)) return new Consensus("", true);
            common = target;
        }
        return new Consensus(common == null ? "" : common, false);
    }

    public static boolean onCourse(Vector toTarget, Vector cruise) {
        // Full 3D bearing shared with the helmet waypoint. Map flattening is
        // visualization only; moving-target closing speed belongs to ETA only.
        double error = alignmentDegrees(toTarget, cruise);
        return Double.isFinite(error) && error < OffCourseBrake.MAX_ERROR_DEGREES;
    }

    /** Smooth precision reward: cos(angle)^4, from zero at 90 degrees to full boost head-on. */
    public static double alignmentWeight(Vector toTarget, Vector cruise) {
        double cosine = alignmentCosine(toTarget, cruise);
        if (!Double.isFinite(cosine)) return 0;
        cosine = Math.max(0, cosine);
        double squared = cosine * cosine;
        return squared * squared;
    }

    public static double alignmentDegrees(Vector toTarget, Vector cruise) {
        double cosine = alignmentCosine(toTarget, cruise);
        return Double.isFinite(cosine) ? Math.toDegrees(Math.acos(cosine)) : Double.NaN;
    }

    public static double closingSpeed(Vector toTarget, Vector relativeVelocity) {
        double distance = toTarget.length();
        if (!toTarget.finite() || !relativeVelocity.finite() || !Double.isFinite(distance) || distance <= 1e-8) {
            return Double.NaN;
        }
        return dot(toTarget.multiply(1 / distance), relativeVelocity);
    }

    private static double alignmentCosine(Vector toTarget, Vector cruise) {
        if (!toTarget.finite() || !cruise.finite()) return Double.NaN;
        double distance = toTarget.length(), speed = cruise.length();
        if (!Double.isFinite(distance) || !Double.isFinite(speed) || distance <= 1e-8 || speed <= 1e-8) return Double.NaN;
        return Math.max(-1, Math.min(1, dot(toTarget.multiply(1 / distance), cruise.multiply(1 / speed))));
    }

    private static double dot(Vector a, Vector b) { return a.x() * b.x() + a.y() * b.y() + a.z() * b.z(); }
}
