package io.github.jammersmurph.morecosmonautics.navigation;

/** Double-precision, root-relative orthographic camera shared by picking and drawing. */
public final class ChartOrbitCamera {
    private double yaw = -0.35;
    private double pitch = 0.65;

    public record View(double x, double y, double depth) {}

    public View rotate(StarMapBody.Point point, StarMapBody.Point origin) {
        double x = point.x() - origin.x(), y = point.y() - origin.y(), z = point.z() - origin.z();
        double horizontal = Math.cos(yaw) * x + Math.sin(yaw) * z;
        double forward = -Math.sin(yaw) * x + Math.cos(yaw) * z;
        return new View(horizontal, -Math.cos(pitch) * y + Math.sin(pitch) * forward,
                Math.sin(pitch) * y + Math.cos(pitch) * forward);
    }

    public void orbit(double dx, double dy) {
        if (!Double.isFinite(dx) || !Double.isFinite(dy)) return;
        yaw = Math.IEEEremainder(yaw + dx * 0.008, Math.PI * 2);
        pitch = Math.max(-Math.PI / 2, Math.min(Math.PI / 2, pitch + dy * 0.008));
    }

    public double yaw() { return yaw; }
    public double pitch() { return pitch; }

    public static double clampZoom(double value) {
        return Double.isFinite(value) ? Math.max(0.05, Math.min(1_000_000, value)) : 1;
    }
}
