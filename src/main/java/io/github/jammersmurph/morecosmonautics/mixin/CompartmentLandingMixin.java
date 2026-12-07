package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.PlayerTiltGravity;
import io.github.jammersmurph.morecosmonautics.movement.CompartmentFrame;
import io.github.jammersmurph.morecosmonautics.movement.GravityState;
import io.github.jammersmurph.morecosmonautics.movement.GravityTrace;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Run before Player Tilt's default world-Y landing cancellation. Its custom-gravity
 * branch is not deck flight, so that cancellation otherwise turns floor-normal
 * gravity into tangent slip. Gravity/jumps/stepping remain owned by the public API.
 */
@Mixin(value = Block.class, priority = 900)
public abstract class CompartmentLandingMixin {
    @Inject(method = "updateEntityAfterFallOn", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$landOnCompartmentFloor(BlockGetter level, Entity entity, CallbackInfo ci) {
        if (!(entity instanceof Player player) || !SpaceMovement.usesShipGravity(player)
                || !ModList.get().isLoaded("aero_player_tilt") || !PlayerTiltGravity.ownsGravity(player)) return;
        var motion = player.getDeltaMovement();
        var result = CompartmentFrame.land(new Vector3d(motion.x, motion.y, motion.z),
                ((GravityState) player).morecosmonautics$gravityFrame());
        GravityTrace.record(player, "landing-before", result);
        player.setDeltaMovement(result.x, result.y, result.z);
        GravityTrace.record(player, "landing-after", result);
        ci.cancel();
    }
}
