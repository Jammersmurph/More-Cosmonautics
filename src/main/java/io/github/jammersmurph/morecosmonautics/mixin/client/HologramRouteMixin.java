package io.github.jammersmurph.morecosmonautics.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.devce.rocketnautics.client.DeepSpaceHandler;
import io.github.jammersmurph.morecosmonautics.brake.BrakeOrbitAccess;
import io.github.jammersmurph.morecosmonautics.brake.StoppedBrakeOrbit;
import io.github.jammersmurph.morecosmonautics.client.HologramRouteRenderer;
import io.github.jammersmurph.morecosmonautics.client.CruiseView;
import it.unimi.dsi.fastutil.Pair;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Camera;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.client.render.HologramTableRenderer", remap = false)
public abstract class HologramRouteMixin {
    @ModifyExpressionValue(method = "renderSafe", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/common/ModConfigSpec$IntValue;getAsInt()I"))
    private int morecosmonautics$skipRadialOrbitPreview(int predictionSteps) {
        // Native preview spacing requires a Keplerian orbit and normalizes both velocity and acceleration.
        // Skip the whole preview branch, including its intersection pass, until a native orbit resumes.
        if (DeepSpaceHandler.getReceivedPosition() instanceof BrakeOrbitAccess access
                && access.morecosmonautics$brakeOrbit() instanceof StoppedBrakeOrbit) {
            return 0;
        }
        return predictionSteps;
    }

    @WrapOperation(method = "renderSafe", at = @At(value = "INVOKE",
            target = "Ldev/devce/rocketnautics/client/DeepSpaceHandler;renderHologram(Ldev/devce/rocketnautics/shaded/hipparchus/geometry/euclidean/threed/Vector3D;Ldev/devce/rocketnautics/shaded/orekit/frames/Frame;Ldev/devce/rocketnautics/content/orbit/universe/UniverseDefinition;Ldev/devce/rocketnautics/shaded/orekit/time/AbsoluteDate;DDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)Lit/unimi/dsi/fastutil/Pair;"))
    private Pair<?, ?> morecosmonautics$drawCourse(@Coerce Object observer, @Coerce Object frame,
            @Coerce Object universe, @Coerce Object date, double scale, double range,
            PoseStack poses, MultiBufferSource buffers, Operation<Pair<?, ?>> original,
            @Coerce BlockEntity table, float partialTick, PoseStack tablePoses,
            MultiBufferSource tableBuffers, int light, int overlay) {
        Pair<?, ?> result = original.call(observer, frame, universe, date, scale, range, poses, buffers);
        HologramRouteRenderer.render(table, observer, frame, universe, date, scale, range, poses, buffers);
        return result;
    }

    // Preserve native vectors; only avoid normalizing a zero-length arrow.
    @WrapOperation(method = "renderSafe", at = @At(value = "INVOKE", ordinal = 0,
            target = "Ldev/devce/rocketnautics/client/render/HologramTableRenderer;renderVelocityVector(Ldev/devce/rocketnautics/shaded/hipparchus/geometry/euclidean/threed/Vector3D;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;)V"))
    private void morecosmonautics$navigationVelocity(@Coerce Object renderer, @Coerce Object velocity,
            MultiBufferSource buffers, PoseStack poses, Camera camera, Operation<Void> original) {
        if (CruiseView.hasHeading(velocity)) original.call(renderer, velocity, buffers, poses, camera);
    }
}
