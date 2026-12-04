package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Replace the existing gravity contribution, never stack a second copy or add torque. */
public final class RagdollGravityMath {
    private RagdollGravityMath() {}

    public static Vector3d impulse(Vector3dc desired, Vector3dc nativeGravity, double mass, double seconds,
            Quaterniondc bodyOrientation) {
        if (!Double.isFinite(mass) || mass <= 0 || !Double.isFinite(seconds) || seconds <= 0 || seconds > 1
                || !new Vector3d(desired).isFinite() || !new Vector3d(nativeGravity).isFinite()
                || !Double.isFinite(bodyOrientation.lengthSquared()) || bodyOrientation.lengthSquared() < 1e-12) {
            return new Vector3d();
        }
        Vector3d world = new Vector3d(desired).sub(nativeGravity).mul(mass * seconds);
        var rotation = new org.joml.Quaterniond(bodyOrientation).normalize();
        Vector3d local = rotation.transformInverse(world, new Vector3d());
        return local.isFinite() ? local : new Vector3d();
    }
}
