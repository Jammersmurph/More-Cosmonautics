package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.fml.ModList;
import org.joml.Vector3d;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import io.github.jammersmurph.morecosmonautics.movement.CompartmentFrame;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Optional bridge to Deep Air 1.0.2's public status API. Reflection keeps optional
 * mod classes out of our class signatures and keeps CI independent of local JARs.
 * Methods are resolved once, not looked up on every tick.
 */
public final class DeepAirGravity {
    private static Api api;
    private static boolean failed;
    private static HostApi hostApi;
    private static boolean hostFailed;

    private DeepAirGravity() {}

    public static void initialize() {
        if (!ModList.get().isLoaded("cosmonauticsdeepair")) {
            return;
        }
        try {
            Class<?> locator = Class.forName("dev.compat.cosmonauticsdeepair.util.SubmarineLocator");
            Method locate = locator.getMethod("findContaining", Entity.class);
            Class<?> subLevel = locate.getReturnType();
            Method pose = subLevel.getMethod("logicalPose");
            Class<?> status = Class.forName("dev.compat.cosmonauticsdeepair.util.LifeSupportStatus");
            api = new Api(locate, pose,
                    pose.getReturnType().getMethod("transformPositionInverse", Vector3d.class),
                    subLevel.getMethod("getUniqueId"),
                    status.getMethod("of", UUID.class, Vector3d.class, long.class),
                    status.getMethod("hasGravity"), pose.getReturnType().getMethod("orientation"));
            MoreCosmonautics.LOGGER.info("Deep Air artificial-gravity bridge enabled");
        } catch (ReflectiveOperationException | LinkageError error) {
            fail(error);
        }
    }

    public static boolean hasGravity(Player player) {
        return gravityFrame(player) != null;
    }

    /** One server-only sample supplies both power state and the exact containing ship's floor. */
    public static Quaternionf gravityFrame(Player player) {
        PlayerFrame sample = playerFrame(player);
        return sample == null ? null : sample.orientation();
    }

    public record PlayerFrame(UUID ship, Quaternionf orientation) {}

    /** Keep powered-compartment ownership and its orientation from the same server sample. */
    public static PlayerFrame playerFrame(Player player) {
        // Do not query Deep Air's static compartment caches from the render/client thread.
        if (!(player.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || player.isPassenger() || api == null || failed) {
            return null;
        }
        try {
            Object subLevel = api.locate.invoke(null, player);
            if (subLevel == null) {
                return null;
            }
            if (RagdollCompat.isRagdoll(subLevel)) return null;
            Object pose = api.pose.invoke(subLevel);
            Vector3d position = new Vector3d(player.getX(), player.getY(), player.getZ());
            api.inversePosition.invoke(pose, position);
            UUID ship = (UUID) api.id.invoke(subLevel);
            Object status = api.status.invoke(null, ship,
                    position, player.level().getGameTime());
            return (boolean) api.hasGravity.invoke(status)
                    ? new PlayerFrame(ship, CompartmentFrame.normalized(
                            new Quaternionf((Quaterniondc) api.orientation.invoke(pose))))
                    : null;
        } catch (ReflectiveOperationException | LinkageError error) {
            fail(error);
            return null;
        }
    }

    /** Server-only point sampling for physical ragdoll bodies, not the hidden seated player. */
    public static Vector3d ragdollAcceleration(ServerLevel level, Object body, Vector3d worldPosition) {
        Vector3d result = new Vector3d();
        if (failed || hostFailed || !level.getServer().isSameThread()) return null;
        if (api == null) return result; // Deep Air absent: native zero-G, no artificial gravity.
        try {
            if (hostApi == null) {
                Class<?> container = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
                Class<?> sublevel = api.locate.getReturnType();
                hostApi = new HostApi(container.getMethod("getContainer", Level.class),
                        container.getMethod("getAllSubLevels"), sublevel.getMethod("isRemoved"),
                        api.pose.getReturnType().getMethod("orientation"));
            }
            Object container = hostApi.container.invoke(null, level);
            if (container == null) return result;
            boolean found = false;
            for (Object host : (Iterable<?>) hostApi.all.invoke(container)) {
                if (host == body || (boolean) hostApi.removed.invoke(host) || RagdollCompat.isRagdoll(host)) continue;
                Object pose = api.pose.invoke(host);
                Vector3d local = new Vector3d(worldPosition);
                api.inversePosition.invoke(pose, local);
                Object status = api.status.invoke(null, api.id.invoke(host), local, level.getGameTime());
                if (!(boolean) api.hasGravity.invoke(status)) continue;
                // Do not arbitrarily select a floor when powered compartments overlap.
                if (found) return new Vector3d();
                ((Quaterniondc) hostApi.orientation.invoke(pose)).transform(new Vector3d(0, -11, 0), result);
                found = true;
            }
            return result;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            hostFailed = true;
            MoreCosmonautics.LOGGER.warn("Ragdoll compartment gravity unavailable; keeping native ragdoll physics", error);
            return null;
        }
    }

    private static void fail(Throwable error) {
        if (!failed) {
            MoreCosmonautics.LOGGER.error(
                    "Deep Air gravity integration failed; artificial gravity will not be overridden", error);
        }
        failed = true;
    }

    public static String availability() {
        return failed ? "API error (see log)" : api == null ? "not installed" : "available";
    }

    /** Read-only diagnostics, requested explicitly rather than scanning every tick. */
    public static List<String> diagnose(Player player) {
        List<String> lines = new ArrayList<>();
        lines.add("Deep Air bridge: " + availability());
        if (player.level().isClientSide() || api == null || failed) {
            return lines;
        }
        try {
            Object ship = api.locate.invoke(null, player);
            if (ship == null) {
                lines.add("Containing Sable ship: NOT FOUND. Is this room on an assembled ship?");
                return lines;
            }
            UUID id = (UUID) api.id.invoke(ship);
            Vector3d local = new Vector3d(player.getX(), player.getY(), player.getZ());
            api.inversePosition.invoke(api.pose.invoke(ship), local);
            lines.add("Ship: " + id + " | Player plot position: " + BlockPos.containing(local.x, local.y, local.z));
            Class<?> registry = Class.forName("com.maxenonyme.createsubmarine.submarine.util.SubLevelRegistry");
            Level registered = (Level) registry.getMethod("getLevel", UUID.class).invoke(null, id);
            lines.add("Deep Seas registered level: " + (registered == null ? "MISSING"
                    : registered.dimension().location() + " | matches current: " + (registered == player.level())));

            Class<?> tracker = Class.forName("com.maxenonyme.createsubmarine.submarine.compartment.CompartmentTracker");
            List<?> compartments = (List<?>) tracker.getMethod("getCompartments", UUID.class).invoke(null, id);
            Object status = api.status.invoke(null, id, local, player.level().getGameTime());
            lines.add("Compartments: " + compartments.size()
                    + " | sealed: " + status.getClass().getMethod("sealed").invoke(status)
                    + " | breached: " + status.getClass().getMethod("breached").invoke(status)
                    + " | breathable: " + status.getClass().getMethod("breathable").invoke(status)
                    + " | hasGravity: " + api.hasGravity.invoke(status));
            if (compartments.isEmpty()) {
                lines.add("Deep Seas has no compartment scan for this ship; power alone cannot activate compartment gravity.");
            }
            Class<?> generator = Class.forName("dev.compat.cosmonauticsdeepair.util.GravityGeneratorBlockEntity");
            Method active = generator.getMethod("isActive");
            Set<BlockPos> seen = new HashSet<>();
            int found = 0;
            for (Object compartment : compartments) {
                Class<?> type = compartment.getClass();
                Set<?> internal = (Set<?>) type.getMethod("internal").invoke(compartment);
                Set<?> hull = (Set<?>) type.getMethod("hull").invoke(compartment);
                Set<Object> positions = new HashSet<>(internal);
                positions.addAll(hull);
                for (Object value : positions) {
                    if (!(value instanceof BlockPos position) || !seen.add(position)) {
                        continue;
                    }
                    BlockEntity blockEntity = player.level().getBlockEntity(position);
                    if (!generator.isInstance(blockEntity)) {
                        continue;
                    }
                    found++;
                    if (found <= 8) {
                        IEnergyStorage energy = (IEnergyStorage) generator.getField("energyStorage").get(blockEntity);
                        int cost = 5 + (int) Math.ceil(internal.size() * 0.5);
                        lines.add("Generator " + position + " | FE: " + energy.getEnergyStored()
                                + " | redstone: " + player.level().hasNeighborSignal(position)
                                + " | upstream active: " + active.invoke(blockEntity)
                                + " | compartment sealed: " + type.getMethod("sealed").invoke(compartment)
                                + " | estimated FE/t: " + cost);
                    }
                }
            }
            lines.add("Generators found in tracked compartments: " + found);
        } catch (ReflectiveOperationException | LinkageError error) {
            MoreCosmonautics.LOGGER.error("Deep Air diagnostic query failed", error);
            lines.add("Diagnostic API error; see latest.log.");
        }
        return lines;
    }

    private record Api(Method locate, Method pose, Method inversePosition,
                        Method id, Method status, Method hasGravity, Method orientation) {}
    private record HostApi(Method container, Method all, Method removed, Method orientation) {}
}
