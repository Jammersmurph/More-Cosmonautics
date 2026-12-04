package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import io.github.jammersmurph.morecosmonautics.movement.EngineImpulseAccess;
import io.github.jammersmurph.morecosmonautics.movement.EngineImpulseBatch;
import io.github.jammersmurph.morecosmonautics.movement.EngineImpulseTransfer;
import io.github.jammersmurph.morecosmonautics.movement.ShipThrustRules;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Transfers only engine translation actually accepted by native physics; angular impulses stay native. */
public final class CruiseEngineHandoff {
    private static volatile Api api;
    private static boolean failed;
    private static final ThreadLocal<BlockEntity> QUEUED_ENGINE = new ThreadLocal<>();
    private CruiseEngineHandoff() {}

    public record Capture(Object handle, ShipCruiseBridge.Context context, Vector before) {}
    @FunctionalInterface public interface Submit { void apply(Vector3dc linear, Vector3dc torque, boolean wake); }

    public static BlockEntity queuedEngine(BlockEntity engine) {
        BlockEntity previous = QUEUED_ENGINE.get();
        if (engine == null) QUEUED_ENGINE.remove(); else QUEUED_ENGINE.set(engine);
        return previous;
    }

    private static boolean eligible(BlockEntity engine) {
        return !failed && engine != null && engine.getLevel() != null && !engine.getLevel().isClientSide()
                && SpaceRules.isDeepSpace(engine.getLevel().dimension().location().toString())
                && !ShipThrustRules.isRcs(BuiltInRegistries.BLOCK.getKey(engine.getBlockState().getBlock()).getPath())
                && NavigationSettings.DISTANCE_COMPRESSION.get() > 1;
    }

    public static Capture begin(Object handle, BlockEntity engine, Object explicitShip) {
        if (!eligible(engine)) return null;
        try {
            resolve();
            if (!(boolean) api.valid.invoke(handle)) return null;
            Object ship = explicitShip == null ? ShipCruiseBridge.containingShip(engine) : explicitShip;
            var context = ShipCruiseBridge.context(ship, engine);
            if (context == null || !CruiseBridge.allowsImmediateShipHandoff(context.position())) return null;
            Vector before = vector((Vector3dc) api.velocity.invoke(handle, new Vector3d()));
            return before.finite() ? new Capture(handle, context, before) : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
            return null;
        }
    }

    public static void finish(Capture capture) {
        if (capture == null) return;
        try {
            Vector after = vector((Vector3dc) api.velocity.invoke(capture.handle, new Vector3d()));
            EngineImpulseTransfer.commit(capture.before, after,
                    delta -> api.addVelocity.invoke(capture.handle, nativeVector(delta), new Vector3d()),
                    delta -> api.export.invoke(capture.context.instance(), capture.context.id(),
                            nativeVector(delta), capture.context.mass()));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    /** Runs only at Propulsion's accepted native queue submission, after its caps/core rules. */
    public static void recordQueued(Object group, Object ship, Vector3dc impulse) {
        BlockEntity engine = QUEUED_ENGINE.get();
        if (!eligible(engine)) return;
        try {
            resolve();
            Object total = api.forceTotal.invoke(group);
            ((EngineImpulseAccess) total).morecosmonautics$engineImpulses().add(ship, engine, impulse);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(error); // Tagging failure never stops native queue submission.
        }
    }

    public static void applyQueued(Object handle, Vector3dc fullLinear, Vector3dc fullTorque, boolean wake,
            EngineImpulseBatch.Pending engines, Submit nativeSubmit) {
        Capture capture = engines == null ? null : begin(handle, engines.engine(), engines.ship());
        applyCaptured(capture, fullLinear, fullTorque, wake,
                engines == null ? new Vector3d() : engines.impulse(), nativeSubmit);
    }

    private static void applyCaptured(Capture capture, Vector3dc fullLinear, Vector3dc fullTorque, boolean wake,
            Vector3dc engineImpulse, Submit nativeSubmit) {
        if (capture == null || engineImpulse.lengthSquared() == 0) {
            nativeSubmit.apply(fullLinear, fullTorque, wake);
            return;
        }
        // Split the SAME accepted native total, not a second engine force. Measure
        // its engine-only response independently of RCS/drag/other queued forces.
        Vector3d remainder = new Vector3d(fullLinear).sub(engineImpulse);
        nativeSubmit.apply(engineImpulse, new Vector3d(), wake);
        finish(capture);
        nativeSubmit.apply(remainder, fullTorque, wake);
    }

    private static Vector vector(Vector3dc v) { return new Vector(v.x(), v.y(), v.z()); }
    private static Vector3d nativeVector(Vector v) { return new Vector3d(v.x(), v.y(), v.z()); }

    private static void fail(Throwable error) {
        if (!failed) MoreCosmonautics.LOGGER.warn(
                "Immediate cruise engine handoff unavailable; retaining native ship-to-orbit handling", error);
        failed = true;
    }

    private static void resolve() throws ReflectiveOperationException {
        if (api != null) return;
        ClassLoader loader = CruiseEngineHandoff.class.getClassLoader();
        Class<?> handle = Class.forName("dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle", false, loader);
        Class<?> instance = Class.forName("dev.devce.rocketnautics.content.orbit.DeepSpaceInstance", false, loader);
        Class<?> group = Class.forName("dev.ryanhcode.sable.api.physics.force.QueuedForceGroup", false, loader);
        api = new Api(handle.getMethod("isValid"), handle.getMethod("getLinearVelocity", Vector3d.class),
                handle.getMethod("addLinearAndAngularVelocity", Vector3dc.class, Vector3dc.class),
                instance.getMethod("applyVelocity", UUID.class, Vector3dc.class, double.class),
                group.getMethod("getForceTotal"));
    }

    private record Api(Method valid, Method velocity, Method addVelocity, Method export, Method forceTotal) {}
}
