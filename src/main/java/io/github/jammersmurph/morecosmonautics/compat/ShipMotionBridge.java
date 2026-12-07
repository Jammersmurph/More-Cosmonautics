package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.CruiseAccess;
import io.github.jammersmurph.morecosmonautics.movement.ShipMotionRules;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import io.github.jammersmurph.morecosmonautics.brake.BrakeRules;
import io.github.jammersmurph.morecosmonautics.brake.OrbitalBrakeController;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Server-tick ownership/protection snapshots; physics callbacks never scan ships, courses or the universe. */
public final class ShipMotionBridge {
    private static Api api;
    private static boolean warned;
    private static final Map<Object, Context> CONTEXTS = new ConcurrentHashMap<>();
    private static final Map<Object, Safety> SAFETY = new ConcurrentHashMap<>();
    private static final Map<Object, Brake> BRAKES = new HashMap<>(); // Server-thread only.
    private ShipMotionBridge() {}

    public record Context(Object instance, Object position, Object ship, UUID id, long sampledAt) {}
    private record Safety(Object instance, String blocker, long sampledAt) {}
    private record Brake(UUID player, UUID ship) {}

    public static Context context(Object ship) {
        Context context = ship == null ? null : CONTEXTS.get(ship);
        return context != null && System.nanoTime() - context.sampledAt() < 1_000_000_000L ? context : null;
    }

    /** Called around native propagation, only on the server thread. Brake executes after native queued deltas were consumed. */
    public static void sample(Object instance, MinecraftServer server, boolean processBrake) {
        CONTEXTS.entrySet().removeIf(entry -> entry.getValue().instance() == instance);
        SAFETY.entrySet().removeIf(entry -> entry.getValue().instance() == instance);
        Brake request = processBrake ? BRAKES.remove(instance) : null;
        try {
            resolve();
            Object position = api.position.invoke(instance);
            var state = ((CruiseAccess) position).morecosmonautics$cruise();
            var loaded = new ArrayList<Object>();
            api.collect.invoke(instance, server, (Consumer<Object>) loaded::add);
            var ships = new ArrayList<Object>();
            boolean unknown = false;
            for (Object ship : loaded) {
                if (!api.shipType.isInstance(ship)) { unknown = true; continue; }
                if ((boolean) api.removed.invoke(ship)) continue;
                if (!RagdollCompat.isRagdoll(ship)) ships.add(ship);
            }
            var ids = new ArrayList<UUID>();
            for (Object ship : ships) ids.add((UUID) api.id.invoke(ship));
            int unloadedCount = 0;
            for (Object id : ((Map<?, ?>) api.unloaded.invoke(instance)).keySet()) {
                if (!ids.contains(id) && !state.ragdollBodies.contains(id.toString())) unloadedCount++;
            }
            unknown |= unloadedCount != 0;
            if (processBrake) {
                OrbitalBrakeController.applyInInstance(instance, position, server, ships,
                        !unknown && ships.size() == 1);
            }
            UUID candidate = ids.isEmpty() ? null : ids.getFirst();
            String blocker = ships.size() != 1 ? "native instance contains " + ships.size()
                    + " loaded spacecraft (requires exactly one)"
                    : unknown ? "native instance contains " + unloadedCount
                    + " unloaded spacecraft or unrecognized occupants"
                    : CruiseBridge.motionAssistanceBlocker(position);
            long sampledAt = System.nanoTime();
            for (Object ship : ships) SAFETY.put(ship, new Safety(instance, blocker, sampledAt));
            if (!ShipMotionRules.exclusive(candidate, ids, unknown)
                    || !blocker.isEmpty()) {
                reject(server, request, "Brake cancelled: " + blocker + ".");
                return;
            }
            Object ship = ships.getFirst();
            UUID id = (UUID) api.id.invoke(ship);
            Context context = new Context(instance, position, ship, id, sampledAt);
            CONTEXTS.put(ship, context);
            if (request != null) {
                ServerPlayer player = server.getPlayerList().getPlayer(request.player());
                if (!NavigationSettings.EMERGENCY_ORBIT_BRAKE.get() || player == null || !player.isAlive()
                        || !player.hasPermissions(2) || player.isSpectator()
                        || !id.equals(request.ship()) || aboard(player) != ship) {
                    reject(server, request, "Brake cancelled: player/ship changed, dismounted, or assistance disabled.");
                    return;
                }
                brake(context, 0);
                player.sendSystemMessage(Component.literal(
                        "Emergency brake applied: departure-relative orbital drift and local ship translation stopped."
                        + " Position, spin, clocks and course unchanged. Engines can accelerate again."));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            reject(server, request, "Orbital brake unavailable; check the log.");
            if (!warned) MoreCosmonautics.LOGGER.warn("Ship motion assistance unavailable; native travel retained", error);
            warned = true;
        }
    }

    public static String requestBrake(ServerPlayer player) {
        if (!NavigationSettings.EMERGENCY_ORBIT_BRAKE.get()) return "Emergency orbital brake is disabled by the server.";
        if (!SpaceRules.isDeepSpace(player.level().dimension().location().toString()))
            return "Emergency orbital brake is available only aboard a deep-space ship.";
        if (!player.isAlive() || player.isSpectator()) return "A living aboard player is required.";
        try {
            resolve();
            Object ship = aboard(player);
            if (ship == null) return "Stand on your ship or sit in its seat before using the brake.";
            Context context = context(ship);
            if (context == null) {
                Safety safety = SAFETY.get(ship);
                String reason = safety == null ? "aboard ship has no native-instance safety sample"
                        : System.nanoTime() - safety.sampledAt() >= 1_000_000_000L
                        ? "native-instance safety sample is stale"
                        : safety.blocker().isEmpty() ? "eligible ship has no current motion snapshot" : safety.blocker();
                MoreCosmonautics.LOGGER.info("Emergency brake refused for player {} aboard ship {}: {}",
                        player.getScoreboardName(), api.id.invoke(ship), reason);
                return "Brake refused: " + reason + ".";
            }
            if (BRAKES.containsKey(context.instance())) return "An orbital brake is already queued for this ship.";
            BRAKES.put(context.instance(), new Brake(player.getUUID(), context.id()));
            return "Emergency orbital brake queued for your ship's next native orbital update.";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Could not identify aboard ship for emergency brake", error);
            return "Could not safely identify your ship; no motion changed.";
        }
    }

    private static Object aboard(ServerPlayer player) throws ReflectiveOperationException {
        if (!player.isPassenger() && !player.onGround()) return null;
        try {
            Object ship = api.tracking.invoke(player);
            Object vehicleShip = player.isPassenger()
                    ? api.containing.invoke(player.level(), player.getRootVehicle().blockPosition()) : null;
            if (ship != null && vehicleShip != null && ship != vehicleShip) return null;
            Object selected = vehicleShip == null ? ship : vehicleShip;
            return selected != null && api.shipType.isInstance(selected)
                    && !(boolean) api.removed.invoke(selected) && !RagdollCompat.isRagdoll(selected)
                    && api.level.invoke(selected) == player.level() ? selected : null;
        } catch (ReflectiveOperationException error) { throw error; }
        catch (Throwable error) {
            if (error instanceof VirtualMachineError fatal) throw fatal;
            throw new ReflectiveOperationException("Cannot identify aboard ship", error);
        }
    }

    /** Explicit block assistance bypasses course, clock and near-body gates, but never shared-orbit ownership. */
    public static void brakeBlock(Object instance, Object position, Object ship, int signal)
            throws ReflectiveOperationException {
        resolve();
        double retained = BrakeRules.retention(signal, BrakeRules.TICK_SECONDS);
        if (retained >= 1) return;
        brake(new Context(instance, position, ship, (UUID) api.id.invoke(ship), System.nanoTime()), retained);
    }

    /** Exact owning rigid body only. Used on surfaces and when a deep-space orbit is shared. */
    public static void brakeLocalBlock(Object ship, int signal) throws ReflectiveOperationException {
        resolve();
        double retained = BrakeRules.retention(signal, BrakeRules.TICK_SECONDS);
        if (retained >= 1 || (boolean) api.removed.invoke(ship)) return;
        Object handle = api.handle.invoke(null, ship);
        if (handle == null || !(boolean) api.valid.invoke(handle)) throw new IllegalStateException("Invalid ship body");
        Vector3d before = new Vector3d((Vector3dc) api.localVelocity.invoke(handle, new Vector3d()));
        double keep = BrakeRules.settledRetention(retained, before.length());
        api.addVelocity.invoke(handle, new Vector3d(before).mul(keep - 1), new Vector3d());
    }

    private static void brake(Context context, double retained) throws ReflectiveOperationException {
        Object position = context.position(), ship = context.ship();
        if ((boolean) api.removed.invoke(ship)) throw new IllegalStateException("Removed ship body");
        Object date = api.time.invoke(position), frame = api.frame.invoke(position);
        Object oldCoords = api.currentPv.invoke(position);
        Object cruise = CruiseBridge.cruiseVelocity(position, date, frame);
        if (cruise == null) throw new IllegalStateException("Departure reference unavailable");
        Vector3d cruiseVector = vector(cruise);
        double orbitalKeep = BrakeRules.settledRetention(retained, cruiseVector.length());
        Vector3d newVelocity = ShipMotionRules.brakeVelocity(vector(api.pvVelocity.invoke(oldCoords)),
                cruiseVector.mul(1 - orbitalKeep));
        Object newCoords = api.coordinates.newInstance(date, api.pvPosition.invoke(oldCoords),
                api.vector.newInstance(newVelocity.x, newVelocity.y, newVelocity.z));
        Object handle = api.handle.invoke(null, ship);
        if (handle == null || !(boolean) api.valid.invoke(handle)) throw new IllegalStateException("Invalid ship body");
        Vector3d localBefore = new Vector3d((Vector3dc) api.localVelocity.invoke(handle, new Vector3d()));
        if (!localBefore.isFinite()) throw new IllegalStateException("Invalid local ship motion");
        double localKeep = BrakeRules.settledRetention(retained, localBefore.length());
        Vector3d localExpected = new Vector3d(localBefore).mul(localKeep);
        try {
            api.addVelocity.invoke(handle, new Vector3d(localBefore).mul(localKeep - 1), new Vector3d());
            Vector3d localAfter = new Vector3d((Vector3dc) api.localVelocity.invoke(handle, new Vector3d()));
            if (!localAfter.isFinite() || localAfter.distance(localExpected) > 1e-8 * Math.max(1, localBefore.length()))
                throw new IllegalStateException("Local brake rejected");
            api.init.invoke(position, ((CruiseAccess) position).morecosmonautics$cruise().universe, frame, newCoords);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            try {
                api.init.invoke(position, ((CruiseAccess) position).morecosmonautics$cruise().universe, frame, oldCoords);
                Vector3d localNow = new Vector3d((Vector3dc) api.localVelocity.invoke(handle, new Vector3d()));
                api.addVelocity.invoke(handle, new Vector3d(localBefore).sub(localNow), new Vector3d());
            } catch (ReflectiveOperationException | RuntimeException | LinkageError rollback) { error.addSuppressed(rollback); }
            throw error;
        }
        api.dirty.invoke(api.manager.invoke(context.instance()));
        api.sync.invoke(context.instance());
    }

    private static Vector3d vector(Object value) throws ReflectiveOperationException {
        return new Vector3d((double) api.x.invoke(value), (double) api.y.invoke(value), (double) api.z.invoke(value));
    }
    private static void reject(MinecraftServer server, Brake request, String message) {
        if (request == null) return;
        var player = server.getPlayerList().getPlayer(request.player());
        if (player != null) player.sendSystemMessage(Component.literal(message));
    }
    public static void clear() { CONTEXTS.clear(); SAFETY.clear(); BRAKES.clear(); warned = false; }

    private static void resolve() throws ReflectiveOperationException {
        if (api != null) return;
        var lookup = MethodHandles.publicLookup();
        ClassLoader loader = ShipMotionBridge.class.getClassLoader();
        Class<?> ship = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel", false, loader);
        Class<?> base = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel", false, loader);
        Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable", false, loader);
        var helper = sable.getField("HELPER");
        Object companion = helper.get(null);
        MethodHandle tracking = lookup.findVirtual(helper.getType(), "getTrackingSubLevel",
                MethodType.methodType(base, Entity.class)).bindTo(companion);
        MethodHandle containing = lookup.findVirtual(helper.getType(), "getContaining",
                MethodType.methodType(base, Level.class, Vec3i.class)).bindTo(companion);
        Class<?> instance = Class.forName("dev.devce.rocketnautics.content.orbit.DeepSpaceInstance", false, loader);
        Method position = instance.getMethod("getPosition"), manager = instance.getMethod("getManager");
        Class<?> pos = position.getReturnType();
        Method time = pos.getMethod("getLocalUniverseTime"), frame = pos.getMethod("getFrame");
        Method currentPv = pos.getMethod("getCurrentPVCoords");
        Class<?> coordinates = currentPv.getReturnType();
        Method pvPosition = coordinates.getMethod("getPosition"), pvVelocity = coordinates.getMethod("getVelocity");
        Class<?> vector = pvPosition.getReturnType();
        Class<?> universe = manager.getReturnType().getMethod("getUniverse").getReturnType();
        Class<?> handle = Class.forName("dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle", false, loader);
        api = new Api(ship, position, instance.getMethod("collectLoadedSublevels", MinecraftServer.class, Consumer.class),
                instance.getMethod("getUnloadedSublevels"), ship.getMethod("getUniqueId"), ship.getMethod("isRemoved"),
                ship.getMethod("getLevel"), tracking, containing, time, frame, currentPv, pvPosition, pvVelocity,
                coordinates.getConstructor(time.getReturnType(), vector, vector),
                vector.getConstructor(double.class, double.class, double.class),
                vector.getMethod("getX"), vector.getMethod("getY"), vector.getMethod("getZ"),
                pos.getMethod("init", universe, frame.getReturnType(), coordinates),
                handle.getMethod("of", ship), handle.getMethod("isValid"),
                handle.getMethod("getLinearVelocity", Vector3d.class),
                handle.getMethod("addLinearAndAngularVelocity", Vector3dc.class, Vector3dc.class),
                instance.getMethod("forceClientSync"), manager, manager.getReturnType().getMethod("setDirty"));
    }

    private record Api(Class<?> shipType, Method position, Method collect, Method unloaded, Method id, Method removed,
                       Method level, MethodHandle tracking, MethodHandle containing, Method time, Method frame,
                       Method currentPv, Method pvPosition, Method pvVelocity, Constructor<?> coordinates,
                       Constructor<?> vector, Method x, Method y, Method z, Method init, Method handle, Method valid,
                       Method localVelocity, Method addVelocity, Method sync, Method manager, Method dirty) {}
}
