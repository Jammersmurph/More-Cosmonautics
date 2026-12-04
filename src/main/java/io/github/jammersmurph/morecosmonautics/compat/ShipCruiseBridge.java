package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.CruiseAccess;
import io.github.jammersmurph.morecosmonautics.navigation.CruiseCourse;
import io.github.jammersmurph.morecosmonautics.navigation.ChartRoute;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3dc;

/** Native ship userdata owns courses; players and chart selection never own a shared orbit's target. */
public final class ShipCruiseBridge {
    private static volatile Api api;
    private static boolean warned;
    private ShipCruiseBridge() {}

    public record Context(Object ship, Object instance, Object position, UUID id, double mass) {}

    public static Object containingShip(BlockEntity engine) throws ReflectiveOperationException {
        resolve();
        Object ship;
        try {
            ship = api.containing.invokeWithArguments(api.helper.get(null), engine.getLevel(), engine.getBlockPos());
        } catch (RuntimeException | Error error) {
            throw error;
        } catch (Throwable error) {
            throw new ReflectiveOperationException("Cannot resolve containing server ship", error);
        }
        return api.shipType.isInstance(ship) ? ship : null;
    }

    /** Called only after the chart server has validated an explicit Plot/Clear action. */
    public static void plot(BlockEntity table, Optional<ResourceLocation> target) throws ReflectiveOperationException {
        Object ship = containingShip(table);
        if (ship == null) return; // A stationary hologram still plots its ordinary bearing.
        CompoundTag existing = (CompoundTag) api.userData.invoke(ship);
        CompoundTag changed = existing == null ? new CompoundTag() : existing.copy();
        if (target.isPresent()) changed.putString(CruiseCourse.KEY, target.get().toString());
        else changed.remove(CruiseCourse.KEY);
        api.setUserData.invoke(ship, changed); // Preserve all unrelated native/mod userdata.
    }

    public static void refresh(Object instance, MinecraftServer server) {
        try {
            resolve();
            var state = ((CruiseAccess) api.instancePosition.invoke(instance)).morecosmonautics$cruise();
            Object position = api.instancePosition.invoke(instance);
            var loaded = new ArrayList<Object>();
            api.collect.invoke(instance, server, (Consumer<Object>) loaded::add);
            state.loadedShips = 0;
            Map<?, ?> unloaded = (Map<?, ?>) api.unloaded.invoke(instance);
            var courses = new HashMap<String, String>();
            var occupants = new java.util.HashSet<String>();
            boolean unknown = loaded.size() + unloaded.size() > 512;
            if (!unknown) {
                for (Object ship : loaded) {
                    if (!api.shipType.isInstance(ship) || (boolean) api.removed.invoke(ship)) continue;
                    String id = api.id.invoke(ship).toString();
                    occupants.add(id);
                    if (RagdollCompat.isRagdoll(ship)) {
                        state.ragdollBodies.add(id);
                        continue;
                    }
                    state.ragdollBodies.remove(id);
                    state.loadedShips++;
                    CompoundTag data = (CompoundTag) api.userData.invoke(ship);
                    String target = data == null ? "" : data.getString(CruiseCourse.KEY);
                    boolean malformed = data != null && data.contains(CruiseCourse.KEY)
                            && (!data.contains(CruiseCourse.KEY, Tag.TAG_STRING)
                            || ResourceLocation.tryParse(target) == null || target.length() > 256);
                    if (malformed) unknown = true;
                    if (!malformed && !target.isEmpty()
                            && (target.equals(state.completedCourses.get(id)) || CruiseBridge.hasArrived(position, target))) {
                        clearArrivedCourse(ship, data, target);
                        state.completedCourses.remove(id);
                        target = "";
                        state.syncWanted = true;
                    } else if (!target.equals(state.completedCourses.get(id))) {
                        state.completedCourses.remove(id);
                    }
                    courses.put(id, target);
                }
                for (Object id : unloaded.keySet()) {
                    String key = id.toString();
                    occupants.add(key);
                    if (state.ragdollBodies.contains(key)) continue;
                    if (courses.containsKey(key)) continue;
                    String target = state.shipCourses.get(key);
                    if (target == null) unknown = true;
                    else {
                        if (!target.isEmpty() && (target.equals(state.completedCourses.get(key))
                                || CruiseBridge.hasArrived(position, target))) {
                            state.completedCourses.put(key, target);
                            target = "";
                        }
                        courses.put(key, target);
                    }
                }
            }
            var consensus = CruiseCourse.consensus(courses.values(), unknown);
            if (!state.courseTarget.equals(consensus.target()) || state.courseConflict != consensus.conflict()) {
                state.syncWanted = true;
            }
            state.courseTarget = consensus.target();
            state.courseConflict = consensus.conflict();
            if (!unknown) {
                state.ragdollBodies.retainAll(occupants);
                state.completedCourses.keySet().retainAll(occupants);
                state.shipCourses.clear();
                state.shipCourses.putAll(courses);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            try { ((CruiseAccess) instancePosition(instance)).morecosmonautics$cruise().courseConflict = true; }
            catch (ReflectiveOperationException | RuntimeException ignored) { /* native fallback */ }
            if (!warned) MoreCosmonautics.LOGGER.warn("Ship course consensus unavailable; cruise held at native scale", error);
            warned = true;
        }
    }

    private static void clearArrivedCourse(Object ship, CompoundTag data, String target) throws ReflectiveOperationException {
        CompoundTag changed = data.copy();
        changed.remove(CruiseCourse.KEY);
        api.setUserData.invoke(ship, changed);
        clearArrivedTableRoutes(ship, target);
        MoreCosmonautics.LOGGER.info("Ship navigation course completed on arrival at {}", target);
    }

    private static void clearArrivedTableRoutes(Object ship, String target) {
        try {
            if (api.plot == null) return;
            Object plot = api.plot.invoke(ship);
            if (plot == null) return;
            for (Object holder : (Iterable<?>) api.loadedChunks.invoke(plot)) {
                Object chunk = api.chunk.invoke(holder);
                for (Object value : ((Map<?, ?>) api.blockEntities.invoke(chunk)).values()) {
                    if (!(value instanceof BlockEntity table)
                            || ChartRoute.read(table).map(Object::toString).filter(target::equals).isEmpty()) continue;
                    ChartRoute.write(table.getPersistentData(), Optional.empty());
                    table.setChanged();
                    table.getClass().getMethod("sendData").invoke(table);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Ship course completed, but a hologram arrival update could not be sent", error);
        }
    }

    private static Object instancePosition(Object instance) throws ReflectiveOperationException {
        return instance.getClass().getMethod("getPosition").invoke(instance);
    }

    public static Context context(Object ship, BlockEntity engine) throws ReflectiveOperationException {
        resolve();
        if (ship == null || !api.shipType.isInstance(ship) || (boolean) api.removed.invoke(ship)) return null;
        if (!(engine.getLevel() instanceof ServerLevel level)
                || !SpaceRules.isDeepSpace(level.dimension().location().toString())
                || api.level.invoke(ship) != level) return null;
        Vector3dc p = (Vector3dc) api.posePosition.invoke(api.pose.invoke(ship));
        if (!Double.isFinite(p.x()) || !Double.isFinite(p.y()) || !Double.isFinite(p.z())) return null;
        Object manager = api.managerInstance.invoke(null, level.getServer());
        Object instance = api.instanceAt.invoke(manager, (int) p.x(), (int) p.z());
        if (instance == null || !((AABB) api.bounds.invoke(instance)).contains(p.x(), p.y(), p.z())) return null;
        refresh(instance, level.getServer());
        double mass = (double) api.mass.invoke(api.massTracker.invoke(ship));
        if (!Double.isFinite(mass) || mass <= 0) return null;
        return new Context(ship, instance, api.instancePosition.invoke(instance), (UUID) api.id.invoke(ship), mass);
    }

    private static void resolve() throws ReflectiveOperationException {
        if (api != null) return;
        ClassLoader loader = ShipCruiseBridge.class.getClassLoader();
        Class<?> ship = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel", false, loader);
        Class<?> baseShip = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel", false, loader);
        Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable", false, loader);
        Field helper = sable.getField("HELPER");
        Class<?> instance = Class.forName("dev.devce.rocketnautics.content.orbit.DeepSpaceInstance", false, loader);
        Class<?> manager = instance.getMethod("getManager").getReturnType();
        Method pose = ship.getMethod("logicalPose"), massTracker = ship.getMethod("getMassTracker");
        Method plot = ship.getMethod("getPlot");
        Class<?> holder = Class.forName("dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder", false, loader);
        Method chunk = holder.getMethod("getChunk");
        // Exact JVM lookup avoids enumerating ActiveSableCompanion's unrelated
        // client-returning methods on a dedicated server.
        MethodHandle containing = MethodHandles.publicLookup().findVirtual(helper.getType(), "getContaining",
                MethodType.methodType(baseShip, Level.class, Vec3i.class));
        api = new Api(ship, helper, containing,
                ship.getMethod("getUserDataTag"), ship.getMethod("setUserDataTag", CompoundTag.class),
                ship.getMethod("getUniqueId"), ship.getMethod("isRemoved"), ship.getMethod("getLevel"),
                pose, pose.getReturnType().getMethod("position"), massTracker,
                massTracker.getReturnType().getMethod("getMass"), instance.getMethod("getPosition"),
                instance.getMethod("collectLoadedSublevels", MinecraftServer.class, Consumer.class),
                instance.getMethod("getUnloadedSublevels"), manager.getMethod("getInstance", MinecraftServer.class),
                manager.getMethod("getInstanceForPos", int.class, int.class), instance.getMethod("boundingBox"),
                plot, plot.getReturnType().getMethod("getLoadedChunks"), chunk, chunk.getReturnType().getMethod("getBlockEntities"));
    }

    private record Api(Class<?> shipType, Field helper, MethodHandle containing, Method userData, Method setUserData,
                       Method id, Method removed, Method level, Method pose, Method posePosition,
                       Method massTracker, Method mass, Method instancePosition, Method collect, Method unloaded,
                       Method managerInstance, Method instanceAt, Method bounds,
                       Method plot, Method loadedChunks, Method chunk, Method blockEntities) {}
}
