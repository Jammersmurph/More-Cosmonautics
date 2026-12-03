package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Matrix3f;

/** A view-only quaternion frame. Movement continues to use Cosmonautics' native path. */
public final class OrientationMath {
    private static final float RADIANS = (float) (Math.PI / 180.0);

    private OrientationMath() {}

    public static Quaternionf vanilla(float yaw, float pitch) {
        return new Quaternionf().rotationYXZ(-yaw * RADIANS, pitch * RADIANS, 0);
    }

    public static Quaternionf turn(Quaternionf frame, float yawDelta, float pitchDelta) {
        return new Quaternionf(frame).rotateY(-yawDelta * RADIANS)
                .rotateX(pitchDelta * RADIANS).normalize();
    }

    public static Vector3f forward(Quaternionf frame) {
        return frame.transform(new Vector3f(0, 0, 1));
    }

    public static Look look(Quaternionf frame, float previousYaw) {
        Vector3f forward = forward(frame);
        float horizontal = (float) Math.hypot(forward.x, forward.z);
        float yaw = horizontal < 1.0e-6f ? previousYaw
                : (float) Math.toDegrees(Math.atan2(-forward.x, forward.z));
        // Keep the nearest winding so interpolation doesn't spin at +/-180.
        yaw = previousYaw + wrap(yaw - previousYaw);
        float pitch = (float) Math.toDegrees(Math.atan2(-forward.y, horizontal));
        return new Look(yaw, pitch);
    }

    public static Quaternionf cameraTilt(Quaternionf frame, float yaw, float pitch) {
        return new Quaternionf(frame).mul(vanilla(yaw, pitch).conjugate()).normalize();
    }

    public static float rollDegrees(Quaternionf frame, float yaw, float pitch) {
        Quaternionf relative = vanilla(yaw, pitch).conjugate().mul(frame);
        return wrap((float) Math.toDegrees(2 * Math.atan2(relative.z, relative.w)));
    }

    public static Quaternionf swimmingBody(Quaternionf view) {
        // Humanoid rendering faces opposite its local Z. In a prone pose the
        // spine (+Y) follows the gaze, while the skin's front follows view-up.
        Matrix3f basis = new Matrix3f()
                .setColumn(0, view.transform(new Vector3f(-1, 0, 0)))
                .setColumn(1, view.transform(new Vector3f(0, 0, 1)))
                .setColumn(2, view.transform(new Vector3f(0, 1, 0)));
        return new Quaternionf().setFromNormalized(basis).normalize();
    }

    public static boolean valid(Quaternionf frame) {
        return Float.isFinite(frame.x) && Float.isFinite(frame.y)
                && Float.isFinite(frame.z) && Float.isFinite(frame.w)
                && frame.lengthSquared() >= 0.5f && frame.lengthSquared() <= 1.5f;
    }

    private static float wrap(float value) {
        return (value % 360 + 540) % 360 - 180;
    }

    public record Look(float yaw, float pitch) {}
}
