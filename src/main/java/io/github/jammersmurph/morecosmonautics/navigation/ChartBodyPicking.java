package io.github.jammersmurph.morecosmonautics.navigation;

import org.joml.Quaternionfc;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Orthographic ray against the native unit sphere or oriented unit cube, not a generic icon circle. */
public final class ChartBodyPicking {
    private ChartBodyPicking() {}

    public static boolean hit(double dx, double dy, double radius, boolean sphere, Quaternionfc rotation) {
        if (!(radius > 0) || !Double.isFinite(radius) || !Double.isFinite(dx) || !Double.isFinite(dy)) return false;
        double x = dx / radius, y = -dy / radius;
        if (sphere) return x * x + y * y <= 1;
        var inverse = new Quaternionf(rotation).conjugate();
        var start = inverse.transform(new Vector3f((float) x, (float) y, 4));
        var direction = inverse.transform(new Vector3f(0, 0, -1));
        double near = 0, far = Double.POSITIVE_INFINITY;
        for (int axis = 0; axis < 3; axis++) {
            double position = start.get(axis), delta = direction.get(axis);
            if (Math.abs(delta) < 1e-8) {
                if (Math.abs(position) > 1) return false;
            } else {
                double a = (-1 - position) / delta, b = (1 - position) / delta;
                near = Math.max(near, Math.min(a, b));
                far = Math.min(far, Math.max(a, b));
                if (near > far) return false;
            }
        }
        return true;
    }
}
