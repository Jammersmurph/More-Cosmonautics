package io.github.jammersmurph.morecosmonautics.client;

import com.mlh.aero_player_tilt.api.PlayerTiltApi;
import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import io.github.jammersmurph.morecosmonautics.movement.GravityState;
import io.github.jammersmurph.morecosmonautics.movement.CompartmentFrame;
import io.github.jammersmurph.morecosmonautics.compat.PlayerTiltGravity;
import net.minecraft.world.entity.Pose;

/** Uses only Player Tilt's documented public API; does not replace its implementation. */
final class PlayerTiltBridge {
    private static PlayerTiltApi.Handle handle;

    private PlayerTiltBridge() {}

    static void initialize() {
        handle = PlayerTiltApi.forMod(MoreCosmonautics.MOD_ID);
        if (FloorBoots.initialize(handle)) PlayerTiltGravity.floorBootsAvailable(FloorBoots::active);
        handle.addTiltSource(200, context -> {
            Player player = context.player();
            boolean climbing = SpaceMovement.usesShipFrame(player) && player.onClimbable();
            // Native ClimbTiltMixin derives ladder up from this public tilt. Release
            // boots/added gravity on ladders, not the ship-relative body/hitbox frame.
            if (!climbing && (PlayerTiltGravity.prefersFloorBoots(player)
                    || !PlayerTiltGravity.ownsGravity(player))) return null;
            GravityState state = (GravityState) player;
            if (!climbing && state.morecosmonautics$gravityPosePending() && player.getPose() != Pose.SWIMMING
                    && !PlayerTiltGravity.aligned(player)) return null;
            return PlayerTiltApi.Tilt.of(CompartmentFrame.tilt(state.morecosmonautics$gravityFrame()))
                    .withFree(true).withHitbox(true).withCamera(true);
        });
        handle.addTiltSource(200, context -> SpaceMovement.isFloating(context.player())
                ? PlayerTiltApi.Tilt.of(new Quaternionf())
                    .withFree(true).withHitbox(true).withCamera(false)
                : null);
        handle.addTiltSettingsSource((player, current) -> {
            if (SpaceMovement.usesShipFrame(player) && !handle.state(player, 1.0f).booted()) {
                return current.withPredictLanding(false).withRotateCamera(true).withTurnWithDeck(true);
            }
            return SpaceMovement.isFloating(player)
                    ? current.withPredictLanding(false).withTurnWithDeck(false).withSticky(false) : null;
        });
        // On exit we decline: Player Tilt owns the ease-out and the normal deck again.
    }

    static boolean drives(Player player) {
        return MoreCosmonautics.MOD_ID.equals(handle.state(player, 1.0f).drivenBy());
    }

    static boolean suppressed() {
        return handle.isSuppressed();
    }
}
