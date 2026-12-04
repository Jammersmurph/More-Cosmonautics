package io.github.jammersmurph.morecosmonautics.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.jammersmurph.morecosmonautics.client.HologramRouteRenderer;
import io.github.jammersmurph.morecosmonautics.client.CruiseView;
import it.unimi.dsi.fastutil.Pair;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Camera;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.client.render.HologramTableRenderer", remap = false)
public abstract class HologramRouteMixin {
    @Unique private Object morecosmonautics$mapFrame;
    @Unique private Object morecosmonautics$mapDate;

    @WrapOperation(method = "renderSafe", at = @At(value = "INVOKE",
            target = "Ldev/devce/rocketnautics/client/DeepSpaceHandler;renderHologram(Ldev/devce/rocketnautics/shaded/hipparchus/geometry/euclidean/threed/Vector3D;Ldev/devce/rocketnautics/shaded/orekit/frames/Frame;Ldev/devce/rocketnautics/content/orbit/universe/UniverseDefinition;Ldev/devce/rocketnautics/shaded/orekit/time/AbsoluteDate;DDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)Lit/unimi/dsi/fastutil/Pair;"))
    private Pair<?, ?> morecosmonautics$drawCourse(@Coerce Object observer, @Coerce Object frame,
            @Coerce Object universe, @Coerce Object date, double scale, double range,
            PoseStack poses, MultiBufferSource buffers, Operation<Pair<?, ?>> original,
            @Coerce BlockEntity table, float partialTick, PoseStack tablePoses,
            MultiBufferSource tableBuffers, int light, int overlay) {
        Pair<?, ?> result = original.call(observer, frame, universe, date, scale, range, poses, buffers);
        morecosmonautics$mapFrame = result.left();
        morecosmonautics$mapDate = date;
        HologramRouteRenderer.render(table, observer, frame, universe, date, scale, range, poses, buffers);
        return result;
    }

    // The first velocity vector is the ship's; planetary velocity vectors must remain unscaled.
    @WrapOperation(method = "renderSafe", at = @At(value = "INVOKE", ordinal = 0,
            target = "Ldev/devce/rocketnautics/client/render/HologramTableRenderer;renderVelocityVector(Ldev/devce/rocketnautics/shaded/hipparchus/geometry/euclidean/threed/Vector3D;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/Camera;)V"))
    private void morecosmonautics$navigationVelocity(@Coerce Object renderer, @Coerce Object velocity,
            MultiBufferSource buffers, PoseStack poses, Camera camera, Operation<Void> original) {
        Object mapped = CruiseView.velocity(velocity, morecosmonautics$mapDate, morecosmonautics$mapFrame);
        if (CruiseView.hasHeading(mapped)) original.call(renderer, mapped, buffers, poses, camera);
    }
}
