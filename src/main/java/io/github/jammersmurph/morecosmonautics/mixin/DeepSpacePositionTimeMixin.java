package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.movement.TravelTimeControl;
import io.github.jammersmurph.morecosmonautics.movement.TravelTimeState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.orbit.universe.DeepSpacePosition", remap = false)
public abstract class DeepSpacePositionTimeMixin implements TravelTimeState {
    @Unique
    private final TravelTimeControl morecosmonautics$timeControl = new TravelTimeControl();

    @Override
    public TravelTimeControl morecosmonautics$travelTimeControl() {
        return morecosmonautics$timeControl;
    }

    @Inject(method = "setTimescale", at = @At("TAIL"))
    private void morecosmonautics$preserveExplicitTimescale(int timescale, CallbackInfo ci) {
        morecosmonautics$timeControl.externalChange();
    }
}
