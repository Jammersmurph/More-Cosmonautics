package io.github.jammersmurph.morecosmonautics.mixin.client;

import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class FloatingInputMixin {
    @Inject(method = "isMovingSlowly", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$poseIsNotGroundCrawling(CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer player = (LocalPlayer) (Object) this;
        if (SpaceMovement.isFloating(player)) {
            // Keep native voluntary crouch behavior, but don't add ground-crawl
            // slowdown just because the space presentation uses a swimming pose.
            cir.setReturnValue(player.isCrouching());
        }
    }
}
