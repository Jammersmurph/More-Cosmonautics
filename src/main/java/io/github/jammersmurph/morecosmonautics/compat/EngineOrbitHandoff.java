package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.EngineOrbitLedger;
import io.github.jammersmurph.morecosmonautics.movement.EngineOrbitTransfer;
import io.github.jammersmurph.morecosmonautics.movement.ShipMotionRules;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationMath.Vector;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Engine response only, independent of courses/compression. Native fuel, torque and force acceptance stay in charge. */
public final class EngineOrbitHandoff {
    private static volatile Api api;
    private static volatile boolean failed;
    private static final ThreadLocal<BlockEntity> QUEUED_ENGINE = new ThreadLocal<>();
    private static final ClassValue<Field> OWNERS = new ClassValue<>() {
        @Override protected Field computeValue(Class<?> type) {
            try { return type.getField("blockEntity"); }
            catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
        }
    };
    private EngineOrbitHandoff() {}

    public record Capture(Object handle, ShipMotionBridge.Context context, Vector before, double mass) {}
    @FunctionalInterface public interface Submit { void apply(Vector3dc linear, Vector3dc torque, boolean wake); }

    public static BlockEntity owner(Object behaviour) {
        try { return (BlockEntity) OWNERS.get(behaviour.getClass()).get(behaviour); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError error) { fail(error); return null; }
    }

    public static BlockEntity queuedEngine(BlockEntity engine) {
        BlockEntity previous = QUEUED_ENGINE.get();
        if (engine == null) QUEUED_ENGINE.remove(); else QUEUED_ENGINE.set(engine);
        return previous;
    }

    private static boolean eligible(BlockEntity engine) {
        return !failed && engine != null && engine.getLevel() != null && !engine.getLevel().isClientSide()
                && SpaceRules.isDeepSpace(engine.getLevel().dimension().location().toString())
                && !ShipMotionRules.rcs(BuiltInRegistries.BLOCK.getKey(engine.getBlockState().getBlock()).getPath())
                && NavigationSettings.RESPONSIVE_SHIP_ENGINES.get();
    }

    public static Capture begin(Object handle, BlockEntity engine, Object explicitShip) {
        if (!eligible(engine)) return null;
        try {
            resolve();
            if (!(boolean) api.valid.invoke(handle)) return null;
            Object ship = explicitShip == null ? ShipCruiseBridge.containingShip(engine) : explicitShip;
            var context = ShipMotionBridge.context(ship);
            if (context == null || api.level.invoke(ship) != engine.getLevel()
                    || (boolean) api.removed.invoke(ship) || (int) api.clock.invoke(context.position()) != 1) return null;
            double mass = (double) api.mass.invoke(api.massTracker.invoke(ship));
            Vector before = vector((Vector3dc) api.velocity.invoke(handle, new Vector3d()));
            return before.finite() && Double.isFinite(mass) && mass > 0
                    ? new Capture(handle, context, before, mass) : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) { fail(error); return null; }
    }

    public static void finish(Capture capture) {
        if (capture == null) return;
        try {
            Vector after = vector((Vector3dc) api.velocity.invoke(capture.handle, new Vector3d()));
            EngineOrbitTransfer.commit(capture.before, after,
                    delta -> api.addVelocity.invoke(capture.handle, nativeVector(delta), new Vector3d()),
                    delta -> api.export.invoke(capture.context.instance(), capture.context.id(),
                            nativeVector(delta), capture.mass));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) { fail(error); }
    }

    public static void recordQueued(Object group, Object ship, Vector3dc impulse) {
        BlockEntity engine = QUEUED_ENGINE.get();
        if (!eligible(engine)) return;
        try {
            resolve();
            ((EngineOrbitLedger.Access) api.forceTotal.invoke(group)).morecosmonautics$orbitEngines()
                    .add(ship, engine, impulse);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) { fail(error); }
    }

    public static void applyQueued(Object handle, Vector3dc fullLinear, Vector3dc fullTorque, boolean wake,
            EngineOrbitLedger.Pending engines, Submit nativeSubmit) {
        Capture capture = engines == null ? null : begin(handle, engines.engine(), engines.ship());
        if (capture == null || engines.impulse().lengthSquared() == 0) {
            nativeSubmit.apply(fullLinear, fullTorque, wake);
            return;
        }
        Vector3d remainder = new Vector3d(fullLinear).sub(engines.impulse());
        if (!remainder.isFinite()) {
            nativeSubmit.apply(fullLinear, fullTorque, wake);
            return;
        }
        nativeSubmit.apply(engines.impulse(), new Vector3d(), wake);
        finish(capture);
        nativeSubmit.apply(remainder, fullTorque, wake);
    }

    private static Vector vector(Vector3dc v) { return new Vector(v.x(), v.y(), v.z()); }
    private static Vector3d nativeVector(Vector v) { return new Vector3d(v.x(), v.y(), v.z()); }
    private static void fail(Throwable error) {
        if (!failed) MoreCosmonautics.LOGGER.warn("Responsive engine handoff unavailable; using native handling", error);
        failed = true;
    }
    public static void clear() { QUEUED_ENGINE.remove(); failed = false; }

    private static void resolve() throws ReflectiveOperationException {
        if (api != null) return;
        ClassLoader loader = EngineOrbitHandoff.class.getClassLoader();
        Class<?> handle = Class.forName("dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle", false, loader);
        Class<?> instance = Class.forName("dev.devce.rocketnautics.content.orbit.DeepSpaceInstance", false, loader);
        Class<?> ship = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel", false, loader);
        Method position = instance.getMethod("getPosition"), massTracker = ship.getMethod("getMassTracker");
        Class<?> group = Class.forName("dev.ryanhcode.sable.api.physics.force.QueuedForceGroup", false, loader);
        api = new Api(handle.getMethod("isValid"), handle.getMethod("getLinearVelocity", Vector3d.class),
                handle.getMethod("addLinearAndAngularVelocity", Vector3dc.class, Vector3dc.class),
                instance.getMethod("applyVelocity", UUID.class, Vector3dc.class, double.class),
                group.getMethod("getForceTotal"), position.getReturnType().getMethod("getTimescale"),
                massTracker, massTracker.getReturnType().getMethod("getMass"),
                ship.getMethod("getLevel"), ship.getMethod("isRemoved"));
    }

    private record Api(Method valid, Method velocity, Method addVelocity, Method export, Method forceTotal,
                       Method clock, Method massTracker, Method mass, Method level, Method removed) {}
}
