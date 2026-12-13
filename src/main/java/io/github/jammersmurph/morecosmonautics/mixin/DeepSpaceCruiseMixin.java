package io.github.jammersmurph.morecosmonautics.mixin;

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

    @Inject(method = "write", at = @At("TAIL"))
    private void morecosmonautics$writeNavigation(FriendlyByteBuf buffer, @Coerce Object universe, CallbackInfo ci) {
        morecosmonautics$cruise.write(buffer);
        io.github.jammersmurph.morecosmonautics.brake.BrakeOrbitFactory.write(this, buffer);
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void morecosmonautics$readNavigation(FriendlyByteBuf buffer, @Coerce Object universe,
            CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) {
            morecosmonautics$cruise.read(buffer, universe);
            io.github.jammersmurph.morecosmonautics.brake.BrakeOrbitFactory.read(this, buffer);
        }
    }

    @Inject(method = "copyTo", at = @At("TAIL"))
    private void morecosmonautics$copyNavigation(@Coerce Object target, CallbackInfo ci) {
        morecosmonautics$cruise.copyTo(((CruiseAccess) target).morecosmonautics$cruise());
    }

    @Inject(method = "reset", at = @At("TAIL"))
    private void morecosmonautics$resetNavigation(CallbackInfo ci) { morecosmonautics$cruise.reset(); }
}
