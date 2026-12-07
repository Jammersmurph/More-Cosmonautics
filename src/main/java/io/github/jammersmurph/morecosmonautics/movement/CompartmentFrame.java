package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Ship-local floor math, independent of optional mods and Minecraft runtime. */
public final class CompartmentFrame {
    private CompartmentFrame() {}

    public static Quaternionf normalized(Quaternionfc rotation) {
        if (rotation == null) return null;
        float length = rotation.lengthSquared();
        if (!Float.isFinite(length) || length < 1.0e-12f) return null;
        return new Quaternionf(rotation).normalize();
    }

    /** Player Tilt expects unit down, not an acceleration or a world-Y projection. */
    public static Vector3f down(Quaternionfc rotation) {
        Quaternionf frame = normalized(rotation);
        return frame == null ? null : frame.transform(new Vector3f(0, -1, 0));
    }

    /** Only tilt the up axis; ship orbital/heading yaw must not snap the player's body. */
    public static Quaternionf tilt(Quaternionfc rotation) {
        Vector3f down = down(rotation);
        return down == null ? null : new Quaternionf().rotationTo(0, 1, 0, -down.x, -down.y, -down.z);
    }

    public static boolean aligned(Vector3dc actualUp, Quaternionfc rotation) {
        Vector3f down = down(rotation);
        if (down == null || actualUp == null) return false;
        double length = actualUp.length();
        if (!Double.isFinite(length) || length < 1.0e-9) return false;
        double dot = -(actualUp.x() * down.x + actualUp.y() * down.y + actualUp.z() * down.z) / length;
        return dot >= Math.cos(Math.toRadians(2));
    }

    /** Default floor contact removes only inward normal speed, never deck-tangent motion. */
    public static Vector3d land(Vector3dc motion, Quaternionfc rotation) {
        Quaternionf frame = normalized(rotation);
        Vector3d result = new Vector3d(motion);
        if (frame == null) return result;
        Vector3d down = new Quaterniond(frame).normalize().transform(new Vector3d(0, -1, 0));
        double inward = result.dot(down);
        return inward > 0 ? result.fma(-inward, down) : result;
    }

    /** Apply vanilla's per-axis deadzone in the deck frame, not to fragments of world-space gravity. */
    public static Vector3d settle(Vector3dc motion, Quaternionfc rotation, double threshold) {
        Quaternionf normalized = normalized(rotation);
        Vector3d result = new Vector3d(motion);
        if (normalized == null) return result;
        Quaterniond frame = new Quaterniond(normalized).normalize();
        frame.transformInverse(result);
        if (Math.abs(result.x) < threshold) result.x = 0;
        if (Math.abs(result.y) < threshold) result.y = 0;
        if (Math.abs(result.z) < threshold) result.z = 0;
        return frame.transform(result);
    }
}
