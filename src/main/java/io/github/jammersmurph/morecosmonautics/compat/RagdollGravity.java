package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.RagdollGravityMath;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Replaces only Cosmonautics' local ragdoll anti-gravity contribution in deep space. */
public final class RagdollGravity {
    private static Api api;
    private static boolean failed;
    private static final Map<Object, Sample> SAMPLES = new WeakHashMap<>();
    private RagdollGravity() {}

    public static boolean apply(Object body, Object handle, ServerLevel level, Vector3d worldPosition, double seconds) {
        if (failed || !SpaceMovement.isDeepSpace(level) || !level.getServer().isSameThread()
                || !RagdollCompat.isRagdoll(body)) return false;
        try {
            if (api == null) api = resolve();
            if (!(boolean) api.valid.invoke(handle) || !Double.isFinite(seconds) || seconds <= 0 || seconds > 1) return false;
            Object pose = api.pose.invoke(body);
            double mass = (double) api.mass.invoke(api.massTracker.invoke(body));
            if (!Double.isFinite(mass) || mass <= 0) return false;
            Sample sample = SAMPLES.get(body);
            if (sample == null || sample.level != level || sample.tick != level.getGameTime()) {
                sample = new Sample(level, level.getGameTime(), DeepAirGravity.ragdollAcceleration(level, body, worldPosition));
                SAMPLES.put(body, sample);
            }
            if (sample.acceleration == null) return false;
            Vector3d nativeGravity = (Vector3d) api.gravity.invoke(null, level);
            Quaterniondc orientation = (Quaterniondc) api.orientation.invoke(pose);
            if (!nativeGravity.isFinite() || !sample.acceleration.isFinite()
                    || !Double.isFinite(orientation.lengthSquared()) || orientation.lengthSquared() < 1e-12) return false;
            Vector3d impulse = RagdollGravityMath.impulse(sample.acceleration, nativeGravity, mass, seconds,
                    orientation);
            if (impulse.lengthSquared() > 0) api.linearImpulse.invoke(handle, impulse);
            return true; // Do not also apply Cosmonautics' calibrated anti-gravity impulse.
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            MoreCosmonautics.LOGGER.warn("Ragdoll gravity adapter failed; native physics retained", error);
            return false;
        }
    }

    public static void clear() { SAMPLES.clear(); failed = false; }

    private static Api resolve() throws ReflectiveOperationException {
        Class<?> body = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel");
        Class<?> handle = Class.forName("dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle");
        Method pose = body.getMethod("logicalPose"), tracker = body.getMethod("getMassTracker");
        Class<?> physics = Class.forName("dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData");
        return new Api(pose, pose.getReturnType().getMethod("orientation"), tracker,
                tracker.getReturnType().getMethod("getMass"), handle.getMethod("isValid"),
                handle.getMethod("applyLinearImpulse", Vector3dc.class),
                physics.getMethod("getGravity", net.minecraft.world.level.Level.class));
    }

    private record Sample(ServerLevel level, long tick, Vector3d acceleration) {}
    private record Api(Method pose, Method orientation, Method massTracker, Method mass,
                       Method valid, Method linearImpulse, Method gravity) {}
}
