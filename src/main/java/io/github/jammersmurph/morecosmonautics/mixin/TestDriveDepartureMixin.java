package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.jammersmurph.morecosmonautics.compat.WarpDriveGate;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.waco0311.cosmowarp.block.entity.TestDriveBlockEntity", remap = false)
public abstract class TestDriveDepartureMixin {
    @Shadow
    private boolean firing;
    @Shadow
    private int chargeTicksElapsed;
    @Shadow
    private int fireCountdownTicks;

    @ModifyReturnValue(method = "isArmed", at = @At("RETURN"))
    private boolean morecosmonautics$noSurfaceArming(boolean armed) {
        // Also prevents the armed drive's propulsion-throttling effect outside space.
        return armed && WarpDriveGate.inSpace((BlockEntity) (Object) this);
    }

    @Inject(method = {"beginFireSequence", "executeFire"}, at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$requireSpaceForShortJump(CallbackInfo ci) {
        BlockEntity drive = (BlockEntity) (Object) this;
        if (WarpDriveGate.blocked(drive)) {
            firing = false;
            chargeTicksElapsed = 0;
            fireCountdownTicks = 0;
            drive.setChanged();
            WarpDriveGate.explain(drive);
            ci.cancel();
        }
    }
}
