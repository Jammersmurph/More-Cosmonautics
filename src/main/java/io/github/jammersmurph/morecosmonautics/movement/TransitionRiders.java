package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.TransitionShipLookup;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Iterator;
import java.lang.ref.WeakReference;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Scoped to native surface/deep-space handoffs; no seat creation, free-flight steering, or world loading. */
@EventBusSubscriber(modid = MoreCosmonautics.MOD_ID)
public final class TransitionRiders {
    private static final Map<UUID, Pending> pending = new HashMap<>();
    private static final Map<UUID, Integer> internal = new HashMap<>();
    private static final ThreadLocal<WeakReference<Object>> currentShip = new ThreadLocal<>();
    private TransitionRiders() {}

    public static Iterator<?> captureShips(Iterator<?> iterator) {
        return new Iterator<Object>() {
            @Override public boolean hasNext() { return iterator.hasNext(); }
            @Override public Object next() {
                Object ship = iterator.next();
                currentShip.set(new WeakReference<>(ship));
                return ship;
            }
            @Override public void remove() { iterator.remove(); }
        };
    }

    public static void clearCurrentShip() { currentShip.remove(); }

    private record Vehicle(Entity original, UUID id, UUID host, ResourceLocation type) {}
    private static final class Pending {
        final ServerPlayer player;
        final ServerLevel source, destination;
        final List<Vehicle> vehicles;
        final int started;
        Vec3 arrival;
        int mounted = -1;
        Pending(ServerPlayer player, ServerLevel destination, List<Vehicle> vehicles) {
            this.player = player;
            this.source = player.serverLevel();
            this.destination = destination;
            this.vehicles = List.copyOf(vehicles);
            started = player.server.getTickCount();
        }
    }

    public static void teleport(ServerPlayer player, ServerLevel destination, Runnable nativeTeleport) {
        Pending transfer = null;
        Entity vehicle = player.getVehicle();
        if (vehicle != null && SpaceMovement.isDeepSpace(player.level()) != SpaceMovement.isDeepSpace(destination)) {
            var chain = new ArrayList<Vehicle>();
            while (vehicle != null && chain.size() < 16) {
                UUID host = null;
                try { host = TransitionShipLookup.host(vehicle); }
                catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                    MoreCosmonautics.LOGGER.warn("Cannot identify transitioning seat host; leaving entity discovery native", error);
                }
                chain.add(new Vehicle(vehicle, vehicle.getUUID(), host, BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType())));
                vehicle = vehicle.getVehicle();
            }
            transfer = new Pending(player, destination, chain);
            pending.put(player.getUUID(), transfer);
        }
        enter(player);
        try {
            nativeTeleport.run();
            if (transfer != null) {
                if (player.level() == destination) transfer.arrival = player.position();
                else pending.remove(player.getUUID());
            }
        } catch (RuntimeException | Error error) {
            pending.remove(player.getUUID());
            throw error;
        } finally { leave(player); }
    }

    /** Include only captured vehicles belonging to THIS ship, even when they live in remote plot coordinates. */
    public static List<Entity> candidates(List<Entity> nativeCandidates, ServerLevel source) {
        if (pending.isEmpty()) return nativeCandidates;
        var current = currentShip.get();
        Object ship = current == null ? null : current.get();
        if (ship == null) return nativeCandidates;
        UUID host;
        try { host = TransitionShipLookup.id(ship); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Cannot match transferring seats; leaving discovery native", error);
            return nativeCandidates;
        }
        var result = new ArrayList<>(nativeCandidates);
        for (Pending transfer : pending.values()) {
            if (transfer.source != source || transfer.player.server.getTickCount() != transfer.started) continue;
            for (Vehicle vehicle : transfer.vehicles) {
                if (TransitionSeatRules.matchingHost(host, vehicle.host)
                        && vehicle.original.level() == source && !vehicle.original.isRemoved()
                        && !result.contains(vehicle.original)) result.add(vehicle.original);
            }
        }
        return result;
    }

    public static boolean restoreNative(ServerPlayer player, Entity vehicle, java.util.function.BooleanSupplier restore) {
        if (vehicle == null) return false; // Native code attempts this once, before entity recreation may be ready.
        enter(player);
        try { return restore.getAsBoolean(); }
        finally { leave(player); }
    }

    private static void enter(ServerPlayer player) { internal.merge(player.getUUID(), 1, Integer::sum); }
    private static void leave(ServerPlayer player) {
        internal.computeIfPresent(player.getUUID(), (id, count) -> count == 1 ? null : count - 1);
    }

    @SubscribeEvent
    public static void dismount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityMounting() instanceof ServerPlayer player
                && !internal.containsKey(player.getUUID())) pending.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var iterator = pending.values().iterator();
        while (iterator.hasNext()) {
            Pending transfer = iterator.next();
            ServerPlayer player = transfer.player;
            int age = player.server.getTickCount() - transfer.started;
            Entity riding = player.getVehicle();
            UUID seat = transfer.vehicles.getFirst().id;
            if (player.hasDisconnected() || player.level() != transfer.destination || !player.isAlive()
                    || age > TransitionSeatRules.TIMEOUT_TICKS || player.isShiftKeyDown()
                    || (riding != null && !riding.getUUID().equals(seat))) {
                if (age > TransitionSeatRules.TIMEOUT_TICKS && riding == null && !player.hasDisconnected()) {
                    MoreCosmonautics.LOGGER.warn("Native transition seat {} was not restored for {} within {} ticks",
                            seat, player.getGameProfile().getName(), TransitionSeatRules.TIMEOUT_TICKS);
                }
                iterator.remove();
                continue;
            }
            if (riding == null) {
                if (transfer.mounted >= 0 || transfer.arrival == null || !TransitionSeatRules.retry(age, true, true,
                        false, false, player.position().distanceTo(transfer.arrival))) {
                    iterator.remove(); // Never undo an intentional dismount, teleport, or subsequent boarding.
                    continue;
                }
                boolean ready = true;
                Entity parent = null;
                for (int index = transfer.vehicles.size() - 1; index >= 0; index--) {
                    Vehicle saved = transfer.vehicles.get(index);
                    Entity entity = transfer.destination.getEntity(saved.id);
                    if (entity == null || entity.isRemoved()
                            || !saved.type.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()))) {
                        ready = false;
                        break;
                    }
                    if (parent != null && entity.getVehicle() != parent
                            && (entity.getVehicle() != null || !entity.startRiding(parent, true))) {
                        ready = false;
                        break;
                    }
                    parent = entity;
                }
                if (!ready || parent == null) continue;
                enter(player);
                try {
                    if (!player.startRiding(parent, true)) continue;
                } finally { leave(player); }
                riding = parent;
                MoreCosmonautics.LOGGER.info("Restored {} to native transition seat {} after {} ticks",
                        player.getGameProfile().getName(), seat, age);
            }
            if (transfer.mounted < 0) transfer.mounted = player.server.getTickCount();
            int mountedAge = player.server.getTickCount() - transfer.mounted;
            if (TransitionSeatRules.resync(mountedAge)) {
                // Spawn/chunk packets can reach clients after native's initial passenger packet.
                for (Vehicle saved : transfer.vehicles) {
                    Entity entity = transfer.destination.getEntity(saved.id);
                    if (entity != null && !entity.isRemoved()) player.connection.send(new ClientboundSetPassengersPacket(entity));
                }
            }
            if (mountedAge >= 40) iterator.remove();
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        pending.clear();
        internal.clear();
        currentShip.remove();
    }
}
