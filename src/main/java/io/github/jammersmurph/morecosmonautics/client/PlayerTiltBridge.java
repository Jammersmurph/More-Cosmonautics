package io.github.jammersmurph.morecosmonautics.client;

import com.mlh.aero_player_tilt.api.PlayerTiltApi;
import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;

/** Uses only Player Tilt's documented public API; does not replace its implementation. */
final class PlayerTiltBridge {
    private static PlayerTiltApi.Handle handle;

    private PlayerTiltBridge() {}

    static void initialize() {
        handle = PlayerTiltApi.forMod(MoreCosmonautics.MOD_ID);
        handle.addTiltSource(200, context -> SpaceMovement.isFloating(context.player())
                ? PlayerTiltApi.Tilt.of(new Quaternionf())
                    .withFree(true).withHitbox(true).withCamera(false)
                : null);
        handle.addTiltSettingsSource((player, current) -> SpaceMovement.isFloating(player)
                ? current.withPredictLanding(false).withTurnWithDeck(false).withSticky(false)
                : null);
        // On exit we decline: Player Tilt owns the ease-out and the normal deck again.
    }

    static boolean drives(Player player) {
        return MoreCosmonautics.MOD_ID.equals(handle.state(player, 1.0f).drivenBy());
    }

    static boolean suppressed() {
        return handle.isSuppressed();
    }
}
