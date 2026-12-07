package io.github.jammersmurph.morecosmonautics.client;

import com.mlh.aero_player_tilt.api.PlayerTiltApi;
import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.FloorBootsRules;
import io.github.jammersmurph.morecosmonautics.movement.GravityState;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Public Player Tilt boots integration, gated only by server-synchronized compartment ownership. */
final class FloorBoots {
    private static PlayerTiltApi.Handle handle;
    private static MethodHandle containing;
    private static MethodHandle shipId;
    private static MethodHandle allowed;
    private static UUID previousShip;
    private static boolean warned;

    private FloorBoots() {}

    static boolean initialize(PlayerTiltApi.Handle api) {
        try {
            ClassLoader loader = FloorBoots.class.getClassLoader();
            Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable", false, loader);
            var helper = sable.getField("HELPER");
            Class<?> ship = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel", false, loader);
            // Exact lookup avoids enumerating unrelated client/server methods.
            containing = MethodHandles.publicLookup().findVirtual(helper.getType(), "getContaining",
                    MethodType.methodType(ship, Level.class, Vec3i.class)).bindTo(helper.get(null))
                    .asType(MethodType.methodType(Object.class, Level.class, Vec3i.class));
            shipId = MethodHandles.publicLookup().findVirtual(ship, "getUniqueId",
                    MethodType.methodType(UUID.class)).asType(MethodType.methodType(UUID.class, Object.class));
            Class<?> policy = Class.forName("com.mlh.aero_player_tilt.tilt.TiltPolicy", false, loader);
            allowed = MethodHandles.publicLookup().findStatic(policy, "allowsMagneticBoots",
                    MethodType.methodType(boolean.class));
            handle = api;
            handle.addBootsSource(player -> active(player)
                    ? PlayerTiltApi.BootsSettings.DEFAULT.withLeanStart(0) : null);
            handle.addBootsSurfaceFilter((player, block, pos, face) -> !active(player)
                    || grips(player, pos, face));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            containing = null;
            MoreCosmonautics.LOGGER.warn("Floor-only magnetic boots unavailable; retaining existing floor gravity", error);
            return false;
        }
    }

    static boolean active(Player player) {
        return containing != null && player != null && SpaceMovement.usesShipGravity(player)
                && ((GravityState) player).morecosmonautics$gravityShip() != null && permitted();
    }

    private static boolean permitted() {
        try {
            return (boolean) allowed.invokeExact();
        } catch (Throwable error) {
            warn(error);
            return false;
        }
    }

    private static boolean grips(Player player, BlockPos pos, Direction face) {
        if (face != Direction.UP) return false;
        try {
            Object ship = (Object) containing.invokeExact(player.level(), (Vec3i) pos);
            UUID id = ship == null ? null : (UUID) shipId.invokeExact(ship);
            return FloorBootsRules.grips(((GravityState) player).morecosmonautics$gravityShip(), id, face);
        } catch (Throwable error) {
            warn(error);
            return false;
        }
    }

    private static void warn(Throwable error) {
        if (error instanceof VirtualMachineError fatal) throw fatal;
        if (!warned) MoreCosmonautics.LOGGER.warn(
                "Could not validate magnetic floor permission/ownership; declining attachment", error);
        warned = true;
    }

    /** Withdraw our attachment on power/toggle/host loss, without altering motion or config. */
    static void tick(Player player) {
        if (handle == null) return;
        UUID current = active(player) ? ((GravityState) player).morecosmonautics$gravityShip() : null;
        if (!java.util.Objects.equals(previousShip, current)
                && (previousShip != null || player != null && handle.state(player, 1.0f).booted())) {
            handle.releaseBoots();
        }
        previousShip = current;
    }

    static void clear() {
        if (handle != null && previousShip != null) handle.releaseBoots();
        previousShip = null;
    }
}
