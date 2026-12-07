package io.github.jammersmurph.morecosmonautics.brake;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.RagdollCompat;
import io.github.jammersmurph.morecosmonautics.compat.ShipCruiseBridge;
import io.github.jammersmurph.morecosmonautics.compat.ShipMotionBridge;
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
                if (ship == null || RagdollCompat.isRagdoll(ship)) {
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
    public static void applyInInstance(Object instance, Object position, MinecraftServer server,
            List<Object> loadedShips, boolean exclusive) {
        Map<Object, Controls> controls = gather(server, true);
        for (Object ship : loadedShips) {
            Controls entry = controls.get(ship);
            if (entry == null) continue;
            try {
                if (exclusive) {
                    ShipMotionBridge.brakeBlock(instance, position, ship, entry.power);
                    entry.status(entry.power == 15 ? "Full stop (own ship)" : "Gradual braking (own ship)");
                } else {
                    ShipMotionBridge.brakeLocalBlock(ship, entry.power);
                    entry.status("Local braking only: shared/unknown orbit; orbital braking withheld to protect other ships");
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                entry.status("Brake unavailable: " + error.getClass().getSimpleName() + "; check log");
                warn(error);
            }
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (var entry : gather(event.getServer(), false).entrySet()) {
            try {
                ShipMotionBridge.brakeLocalBlock(entry.getKey(), entry.getValue().power);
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
