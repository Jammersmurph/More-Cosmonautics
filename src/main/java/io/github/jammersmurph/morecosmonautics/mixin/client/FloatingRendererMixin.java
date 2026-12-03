package io.github.jammersmurph.morecosmonautics.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.jammersmurph.morecosmonautics.client.ZeroGView;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class FloatingRendererMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$swimmingFrame(AbstractClientPlayer player, PoseStack poses,
            float age, float bodyYaw, float partialTick, float scale, CallbackInfo ci) {
        if (!SpaceMovement.isFloating(player) || !player.hasPose(Pose.SWIMMING)) {
            return;
        }
        // Rotate the anatomy about the collision-box center, not around the feet.
        // Vanilla will still render and animate the swimming model and its layers.
        float collisionCenter = player.getBbHeight() / (2 * scale);
        float modelCenter = player.getDimensions(Pose.STANDING).height() / (2 * scale);
        poses.translate(0, collisionCenter, 0);
        poses.mulPose(ZeroGView.bodyOrientation(player, partialTick));
        poses.translate(0, -modelCenter, 0);
        ci.cancel(); // No second vanilla pitch/yaw transform on top of the full frame.
    }
}
