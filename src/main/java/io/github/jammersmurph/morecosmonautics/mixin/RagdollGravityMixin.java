package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.RagdollGravity;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.physics.GlobalSpacePhysicsHandler", remap = false)
public abstract class RagdollGravityMixin {
    @Inject(method = "applyZeroGravity", at = @At("HEAD"), cancellable = true)
    private static void morecosmonautics$ragdollGravity(@Coerce Object body, @Coerce Object handle,
            ServerLevel level, Vector3d worldPosition, double seconds, CallbackInfo ci) {
        if (RagdollGravity.apply(body, handle, level, worldPosition, seconds)) ci.cancel();
    }
}
