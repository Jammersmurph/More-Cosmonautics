package io.github.jammersmurph.morecosmonautics.compat;

import com.mlh.aero_player_tilt.api.PlayerTiltApi;
import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.CompartmentFrame;
import io.github.jammersmurph.morecosmonautics.movement.GravityState;
import io.github.jammersmurph.morecosmonautics.movement.GravityTrace;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Optional common-side API registration. No client classes or duplicate gravity impulses. */
public final class PlayerTiltGravity {
    private static PlayerTiltApi.Handle handle;
    private static java.util.function.Predicate<Player> floorBoots = player -> false;

    private PlayerTiltGravity() {}

    public static void initialize() {
        if (!ShipGravityCollision.initialize()) return;
        handle = PlayerTiltApi.forMod(MoreCosmonautics.MOD_ID);
        handle.addGravitySource(entity -> {
            if (!(entity instanceof Player player)) return null;
            boolean owned = ownsGravity(player);
            if (!owned) {
                if (GravityTrace.active(player)) {
                    GravityTrace.record(player, "gravity-source", "declined; booted="
                            + handle.state(player, 1.0f).booted());
                }
                return null;
            }
            if (!prefersFloorBoots(player)
                    && ((GravityState) player).morecosmonautics$gravityPosePending() && !aligned(player)) {
                GravityTrace.record(player, "gravity-source", "waiting for compact-body orientation; zero gravity");
                return Vec3.ZERO;
            }
            var down = CompartmentFrame.down(((GravityState) player).morecosmonautics$gravityFrame());
            if (GravityTrace.active(player)) {
                GravityTrace.record(player, "gravity-source", "supplied=" + down
                        + " tilt-up=" + handle.state(player, 1.0f).up());
            }
            return down == null ? null : new Vec3(down.x, down.y, down.z);
        });
    }

    public static boolean ownsGravity(Player player) {
        return available() && SpaceMovement.usesShipGravity(player)
                && !handle.state(player, 1.0f).booted();
    }

    public static boolean available() {
        return handle != null && ShipGravityCollision.available();
    }

    /** Client bootstrap reports API availability; gameplay authority remains synchronized entity data. */
    public static void floorBootsAvailable(java.util.function.Predicate<Player> available) {
        floorBoots = available;
    }

    public static boolean prefersFloorBoots(Player player) {
        return player.level().isClientSide() && floorBoots.test(player);
    }

    public static boolean aligned(Player player) {
        if (!available()) return false;
        var up = handle.state(player, 1.0f).up();
        return CompartmentFrame.aligned(new Vector3d(up),
                ((GravityState) player).morecosmonautics$gravityFrame());
    }
}
