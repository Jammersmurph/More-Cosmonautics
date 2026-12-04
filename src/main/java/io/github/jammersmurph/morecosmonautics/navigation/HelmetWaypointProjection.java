package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.Optional;
import org.joml.Matrix4fc;
import org.joml.Quaternionfc;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector4f;

/** Projects a direction, not a terrain/block location. Behind-camera targets stay at an edge. */
public final class HelmetWaypointProjection {
    private HelmetWaypointProjection() {}
    public record Marker(double x, double y, boolean edge, double angle) {}

    public static Optional<Marker> project(double x, double y, double z, Quaternionfc camera,
            Matrix4fc projection, int width, int height) {
        var direction = new Vector3d(x, y, z);
        if (!direction.isFinite() || !Double.isFinite(direction.length()) || direction.length() <= 1e-8
                || !Float.isFinite(camera.lengthSquared()) || camera.lengthSquared() < 1e-12
                || width < 80 || height < 100) return Optional.empty();
        direction.normalize().rotate(new Quaterniond(camera).normalize().conjugate());
        return project(direction.x, direction.y, direction.z, projection, width, height);
    }

    /** Runtime path: use the same rendered view/projection as the native universe, not a reconstructed camera. */
    public static Optional<Marker> project(double x, double y, double z, Matrix4fc viewProjection, int width, int height) {
        var direction = new Vector3d(x, y, z);
        if (!direction.isFinite() || !Double.isFinite(direction.length()) || direction.length() <= 1e-8
                || width < 80 || height < 100) return Optional.empty();
        direction.normalize();
        var clip = viewProjection.transform(new Vector4f((float) direction.x, (float) direction.y, (float) direction.z, 0));
        if (!Float.isFinite(clip.x) || !Float.isFinite(clip.y) || !Float.isFinite(clip.w)) return Optional.empty();
        double cx = width / 2.0, cy = height / 2.0;
        double dx = clip.x / Math.max(1e-8, Math.abs(clip.w)) * cx;
        double dy = -clip.y / Math.max(1e-8, Math.abs(clip.w)) * cy;
        double left = 18, right = width - 18, top = 40, bottom = height - 48;
        if (clip.w > 0 && cx + dx >= left && cx + dx <= right && cy + dy >= top && cy + dy <= bottom) {
            return Optional.of(new Marker(cx + dx, cy + dy, false, Math.atan2(dy, dx)));
        }
        if (Math.hypot(dx, dy) < 1e-8) { dx = 0; dy = 1; } // Directly behind: choose a stable bottom arrow.
        double scale = Math.min(dx == 0 ? Double.POSITIVE_INFINITY : (dx > 0 ? right - cx : cx - left) / Math.abs(dx),
                dy == 0 ? Double.POSITIVE_INFINITY : (dy > 0 ? bottom - cy : cy - top) / Math.abs(dy));
        return Optional.of(new Marker(cx + dx * scale, cy + dy * scale, true, Math.atan2(dy, dx)));
    }
}
