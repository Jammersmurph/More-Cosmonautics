package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Apply after Deep Air (1100) and Cosmonautics (1000). The late-added early
// return bypasses their conflicting RETURN modifiers for deep-space players.
@Mixin(value = Entity.class, priority = 900)
public abstract class EntityGravityMixin {
    @Shadow
    protected abstract double getDefaultGravity();

    @Inject(method = "getGravity", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$compartmentGravity(CallbackInfoReturnable<Double> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof Player player && SpaceMovement.isDeepSpace(player.level())) {
            cir.setReturnValue(!player.isNoGravity() && SpaceMovement.hasArtificialGravity(player)
                    ? getDefaultGravity() : 0.0);
        }
    }
}
