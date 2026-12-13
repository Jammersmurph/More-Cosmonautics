package io.github.jammersmurph.morecosmonautics.brake;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.ShipCruiseBridge;
import io.github.jammersmurph.morecosmonautics.compat.OrbitalBrakeBridge;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Server-thread-only loaded block registry. Signals/host ownership are re-read at execution, never persisted as commands. */
public final class OrbitalBrakeController {
    private static final Set<OrbitalBrakeBlockEntity> BLOCKS =
            Collections.newSetFromMap(new IdentityHashMap<>());
    private static boolean warned;

    private OrbitalBrakeController() {}

    public static void track(OrbitalBrakeBlockEntity block) { BLOCKS.add(block); }
    public static void untrack(OrbitalBrakeBlockEntity block) { BLOCKS.remove(block); }
    public static void clear() { BLOCKS.clear(); warned = false; }

    private static final class Controls {
        int power;
        final List<OrbitalBrakeBlockEntity> blocks = new ArrayList<>();
        void add(OrbitalBrakeBlockEntity block, int signal) {
            power = BrakeRules.signal(power, signal); // Multiple blocks never multiply braking.
            blocks.add(block);
        }
        void status(String message) { blocks.forEach(block -> block.status(message)); }
    }

    private static Map<Object, Controls> gather(MinecraftServer server, boolean deepSpace) {
        var result = new IdentityHashMap<Object, Controls>();
        var iterator = BLOCKS.iterator();
        while (iterator.hasNext()) {
            var block = iterator.next();
            if (!(block.getLevel() instanceof ServerLevel level) || level.getServer() != server
                    || !block.currentIn(level)) {
                iterator.remove();
                continue;
            }
            if (SpaceRules.isDeepSpace(level.dimension().location().toString()) != deepSpace) continue;
            int power = block.inputPower();
            if (power == 0) { block.status("Released"); continue; }
            try {
                Object ship = ShipCruiseBridge.containingShip(block);
                if (ship == null) {
                    block.status("Not mounted on a loaded spacecraft");
                    continue;
                }
                result.computeIfAbsent(ship, ignored -> new Controls()).add(block, power);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                block.status("Ship lookup unavailable; check log");
                warn(error);
            }
        }
        return result;
    }

    /** After native queued engine deltas and before propagation, independently of manual clock/course/body range. */
    public static void applyInInstance(Object instance, MinecraftServer server) {
        Map<Object, Controls> controls = gather(server, true);
        try {
            List<Object> loadedShips = OrbitalBrakeBridge.loaded(instance, server);
            int power = 0;
            for (Object ship : loadedShips) {
                Controls entry = controls.get(ship);
                if (entry != null) power = BrakeRules.signal(power, entry.power);
            }
            Object position = instance.getClass().getMethod("getPosition").invoke(instance);
            OrbitalBrakeBridge.brakeOrbit(instance, position, power);
            if (power == 0) return;
            for (Object ship : loadedShips) {
                try { OrbitalBrakeBridge.brakeLocalBlock(ship, power); }
                catch (ReflectiveOperationException | RuntimeException | LinkageError error) { warn(error); }
                Controls entry = controls.get(ship);
                if (entry != null) entry.status(power == 15 ? "Full stop (entire shared instance)"
                        : "Gradual braking (entire shared instance)");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            controls.values().forEach(entry -> entry.status("Brake error; check log"));
            warn(error);
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (var entry : gather(event.getServer(), false).entrySet()) {
            try {
                OrbitalBrakeBridge.brakeLocalBlock(entry.getKey(), entry.getValue().power);
                entry.getValue().status(entry.getValue().power == 15 ? "Full stop (own ship)"
                        : "Gradual braking (own ship)");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                entry.getValue().status("Local brake unavailable; check log");
                warn(error);
            }
        }
    }

    private static void warn(Throwable error) {
        if (!warned) MoreCosmonautics.LOGGER.warn("Orbital brake block could not safely apply braking", error);
        warned = true;
    }
}
