package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.CruiseBridge;
import io.github.jammersmurph.morecosmonautics.movement.CruiseAccess;
import io.github.jammersmurph.morecosmonautics.movement.CruiseState;
import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.orbit.universe.DeepSpacePosition", remap = false)
public abstract class DeepSpaceCruiseMixin implements CruiseAccess {
    @Unique private final CruiseState morecosmonautics$cruise = new CruiseState();

    @Override public CruiseState morecosmonautics$cruise() { return morecosmonautics$cruise; }

    @Inject(method = "propagate", at = @At("HEAD"))
    private void morecosmonautics$beginMetricStep(@Coerce Object universe, CallbackInfoReturnable<Object> cir) {
        CruiseBridge.before(this, universe);
    }

    @Inject(method = "propagate", at = @At("RETURN"))
    private void morecosmonautics$finishMetricStep(@Coerce Object universe, CallbackInfoReturnable<Object> cir) {
        CruiseBridge.after(this);
    }

    @Inject(method = "getPosition(Ldev/devce/rocketnautics/shaded/orekit/time/AbsoluteDate;)Ldev/devce/rocketnautics/shaded/hipparchus/geometry/euclidean/threed/Vector3D;",
            at = @At("RETURN"), cancellable = true)
    private void morecosmonautics$renderMetricPosition(@Coerce Object date, CallbackInfoReturnable<Object> cir) {
        cir.setReturnValue(CruiseBridge.extrapolate(this, date, cir.getReturnValue()));
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void morecosmonautics$writeMetric(FriendlyByteBuf buffer, @Coerce Object universe, CallbackInfo ci) {
        morecosmonautics$cruise.write(buffer);
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void morecosmonautics$readMetric(FriendlyByteBuf buffer, @Coerce Object universe,
            CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) morecosmonautics$cruise.read(buffer, universe);
    }

    @Inject(method = "copyTo", at = @At("TAIL"))
    private void morecosmonautics$copyMetric(@Coerce Object target, CallbackInfo ci) {
        morecosmonautics$cruise.copyTo(((CruiseAccess) target).morecosmonautics$cruise());
    }

    @Inject(method = "reset", at = @At("TAIL"))
    private void morecosmonautics$resetMetric(CallbackInfo ci) { morecosmonautics$cruise.reset(); }
}
