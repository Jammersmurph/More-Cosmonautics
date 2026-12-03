package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Lets a powered Deep Air generator drive Deep Seas' incremental room scanner.
 * Owns a lower-priority driver lease than oxygen devices. Never fills an oxygen
 * tank, marks a room breathable, or changes either mod's energy consumption.
 */
public final class GravityCompartmentScanner {
    private static final Map<BlockEntity, UUID> CLAIMS = new WeakHashMap<>();
    private static Api api;
    private static boolean failed;

    private GravityCompartmentScanner() {}

    public static void tick(BlockEntity generator) {
        Level level = generator.getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        if (!SpaceMovement.isDeepSpace(level)) {
            release(generator);
            return;
        }
        try {
            if (api == null && !failed) {
                api = new Api();
            }
            if (api == null || failed) {
                return;
            }
            if (!(boolean) api.active.invoke(generator)) {
                release(generator);
                return;
            }
            Object ship = api.containing.invoke(api.companion, level, generator.getBlockPos());
            if (ship == null || !api.shipClass.isInstance(ship)) {
                release(generator);
                return;
            }
            UUID id = (UUID) api.id.invoke(ship);
            UUID previous = CLAIMS.get(generator);
            if (previous != null && !previous.equals(id)) {
                release(generator);
            }
            long time = level.getGameTime();
            CLAIMS.put(generator, id);
            // Native oxygen devices use priorities 1/2; priority 0 never steals their work.
            if (!(boolean) api.claim.invoke(null, id, generator.getBlockPos(), 0, time)) {
                return;
            }
            Object bounds = api.bounds.invoke(api.plot.invoke(ship));
            if (bounds == null) {
                return;
            }
            Object registeredBounds = api.plotBounds.newInstance(
                    api.minX.invoke(bounds), api.maxX.invoke(bounds),
                    api.minY.invoke(bounds), api.maxY.invoke(bounds),
                    api.minZ.invoke(bounds), api.maxZ.invoke(bounds));
            api.register.invoke(null, id, ship, level, registeredBounds);
            api.keepAlive.invoke(null, id, time);

            long last = (long) api.lastUpdate.invoke(null, id);
            boolean scanning = (boolean) api.scanning.invoke(null, id);
            if (!scanning && (last == 0 || time < last || time - last >= 200
                    || (boolean) api.dirty.invoke(null, id))) {
                api.begin.invoke(null, id, ship);
                scanning = (boolean) api.scanning.invoke(null, id);
            }
            if (scanning && (boolean) api.step.invoke(null, id, ship, time)) {
                api.pressureRooms.invoke(null, id, api.rooms.invoke(null, id));
            }
        } catch (ReflectiveOperationException | LinkageError error) {
            if (!failed) {
                MoreCosmonautics.LOGGER.error("Gravity-only compartment scanner failed", error);
            }
            failed = true;
        }
    }

    public static void release(BlockEntity generator) {
        if (generator.getLevel() == null || generator.getLevel().isClientSide()) {
            return;
        }
        UUID id = CLAIMS.remove(generator);
        if (id != null && api != null) {
            try {
                api.release.invoke(null, id, generator.getBlockPos(), generator.getLevel().getGameTime());
            } catch (ReflectiveOperationException error) {
                MoreCosmonautics.LOGGER.warn("Could not release gravity scanner lease", error);
            }
        }
        // Deep Seas owns lifecycle expiry/cleanup. Never delete another device's room data.
    }

    public static void clear() {
        CLAIMS.clear();
    }

    private static final class Api {
        final Object companion;
        final Class<?> shipClass;
        final Method containing, id, plot, bounds, minX, maxX, minY, maxY, minZ, maxZ;
        final Method active, claim, release, register, keepAlive, lastUpdate;
        final Method scanning, dirty, begin, step, rooms, pressureRooms;
        final Constructor<?> plotBounds;

        Api() throws ReflectiveOperationException {
            Class<?> companionClass = Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
            companion = companionClass.getField("INSTANCE").get(null);
            containing = companionClass.getMethod("getContaining", Level.class, Vec3i.class);
            Class<?> access = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess");
            shipClass = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
            id = shipClass.getMethod("getUniqueId");
            plot = shipClass.getMethod("getPlot");
            bounds = plot.getReturnType().getMethod("getBoundingBox");
            Class<?> box = bounds.getReturnType();
            minX = box.getMethod("minX");
            maxX = box.getMethod("maxX");
            minY = box.getMethod("minY");
            maxY = box.getMethod("maxY");
            minZ = box.getMethod("minZ");
            maxZ = box.getMethod("maxZ");
            active = Class.forName("dev.compat.cosmonauticsdeepair.util.GravityGeneratorBlockEntity")
                    .getMethod("isActive");
            Class<?> driver = Class.forName("com.maxenonyme.createsubmarine.submarine.system.SubmarineDriverRegistry");
            claim = driver.getMethod("claim", UUID.class, BlockPos.class, int.class, long.class);
            release = driver.getMethod("release", UUID.class, BlockPos.class, long.class);
            Class<?> registry = Class.forName("com.maxenonyme.createsubmarine.submarine.util.SubLevelRegistry");
            Class<?> plotBox = Class.forName("com.maxenonyme.createsubmarine.submarine.util.SubLevelRegistry$PlotBounds");
            plotBounds = plotBox.getConstructor(int.class, int.class, int.class, int.class, int.class, int.class);
            register = registry.getMethod("register", UUID.class, access, Level.class, plotBox);
            Class<?> tracker = Class.forName("com.maxenonyme.createsubmarine.submarine.compartment.CompartmentTracker");
            keepAlive = tracker.getMethod("claimSubmarine", UUID.class, long.class);
            lastUpdate = tracker.getMethod("lastUpdateTick", UUID.class);
            scanning = tracker.getMethod("isScanActive", UUID.class);
            dirty = tracker.getMethod("isStructureDirty", UUID.class);
            begin = tracker.getMethod("beginScanIfIdle", UUID.class, access);
            step = tracker.getMethod("stepScan", UUID.class, access, long.class);
            rooms = tracker.getMethod("getCompartments", UUID.class);
            pressureRooms = Class.forName("com.maxenonyme.createsubmarine.submarine.system.SubmarinePressureSystem")
                    .getMethod("setSealedCompartments", UUID.class, java.util.List.class);
            MoreCosmonautics.LOGGER.info("Gravity-only compartment scanner enabled (no oxygen supplied)");
        }
    }
}
