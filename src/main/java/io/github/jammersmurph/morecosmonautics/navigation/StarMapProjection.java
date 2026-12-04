package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.Optional;
import java.util.OptionalDouble;

/** Fixed angled projection: recognizable orbital rings without a complicated 3D camera. */
public final class StarMapProjection {
    private StarMapProjection() {}

    public record ScreenPoint(double x, double y) {}
    public record Segment(ScreenPoint start, ScreenPoint end) {}

    public static ScreenPoint project(StarMapBody.Point point, StarMapBody.Point center,
            double pixelsPerMeter, double screenX, double screenY) {
        double x = (point.x() - center.x()) * pixelsPerMeter;
        double y = (point.y() - center.y()) * pixelsPerMeter;
        double z = (point.z() - center.z()) * pixelsPerMeter;
        double yaw = -0.35;
        return new ScreenPoint(screenX + x * Math.cos(yaw) - z * Math.sin(yaw),
                screenY + (x * Math.sin(yaw) + z * Math.cos(yaw)) * 0.55 - y * 0.835);
    }

    public static double clampZoom(double zoom) {
        if (!Double.isFinite(zoom)) return 1;
        return Math.max(0.25, Math.min(32, zoom));
    }

    /** Move the screen-space map centre so the projected point under the cursor stays fixed. */
    public static ScreenPoint zoomAt(ScreenPoint center, double mouseX, double mouseY,
            double oldZoom, double newZoom) {
        if (!Double.isFinite(center.x) || !Double.isFinite(center.y)
                || !Double.isFinite(mouseX) || !Double.isFinite(mouseY)) return center;
        double ratio = clampZoom(newZoom) / clampZoom(oldZoom);
        var moved = new ScreenPoint(mouseX + (center.x - mouseX) * ratio,
                mouseY + (center.y - mouseY) * ratio);
        return Double.isFinite(moved.x) && Double.isFinite(moved.y) ? moved : center;
    }

    public static boolean hit(ScreenPoint point, double mouseX, double mouseY, double radius) {
        return Math.hypot(point.x() - mouseX, point.y() - mouseY) <= radius;
    }

    /** Rotation of an upward-pointing arrow into actual motion in the displayed reference frame. */
    public static OptionalDouble motionAngle(StarMapBody.Point velocity) {
        if (velocity == null || !velocity.finite()) return OptionalDouble.empty();
        ScreenPoint direction = project(velocity, new StarMapBody.Point(0, 0, 0), 1, 0, 0);
        if (Math.hypot(direction.x, direction.y) < 1e-6) return OptionalDouble.empty();
        return OptionalDouble.of(Math.atan2(direction.y, direction.x) + Math.PI / 2);
    }

    /** Clip before rasterizing: an off-screen ship must not produce millions of GUI pixels. */
    public static Optional<Segment> clip(ScreenPoint a, ScreenPoint b,
            double left, double top, double right, double bottom) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        if (!Double.isFinite(a.x) || !Double.isFinite(a.y) || !Double.isFinite(dx) || !Double.isFinite(dy)) {
            return Optional.empty();
        }
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {a.x - left, right - a.x, a.y - top, bottom - a.y};
        double enter = 0;
        double exit = 1;
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) return Optional.empty();
            } else {
                double t = q[i] / p[i];
                if (p[i] < 0) enter = Math.max(enter, t);
                else exit = Math.min(exit, t);
                if (enter > exit) return Optional.empty();
            }
        }
        // Clamp rounding/cancellation at extreme astronomical coordinates as well.
        return Optional.of(new Segment(
                new ScreenPoint(Math.max(left, Math.min(right, a.x + enter * dx)),
                        Math.max(top, Math.min(bottom, a.y + enter * dy))),
                new ScreenPoint(Math.max(left, Math.min(right, a.x + exit * dx)),
                        Math.max(top, Math.min(bottom, a.y + exit * dy)))));
    }
}
