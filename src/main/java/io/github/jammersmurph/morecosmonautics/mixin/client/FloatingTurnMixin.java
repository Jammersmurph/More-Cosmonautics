package io.github.jammersmurph.morecosmonautics.mixin.client;

import io.github.jammersmurph.morecosmonautics.client.ZeroGView;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class FloatingTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$freeTurn(double yaw, double pitch, CallbackInfo ci) {
        if ((Object) this instanceof Player player && ZeroGView.turn(player, yaw, pitch)) {
            ci.cancel();
        }
    }
}
