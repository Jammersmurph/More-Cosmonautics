package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.WarpDriveGate;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.waco0311.cosmowarp.block.entity.WarpDriveBlockEntity", remap = false)
public abstract class WarpDriveDepartureMixin {
    @Shadow
    private int chargeTicksRemaining;

    @Shadow
    private void syncToClient() {
        throw new AssertionError("shadow");
    }

    @Inject(method = "beginWarp", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$requireSpaceBeforeCharging(CallbackInfoReturnable<Object> cir) {
        BlockEntity drive = (BlockEntity) (Object) this;
        if (WarpDriveGate.blocked(drive)) {
            WarpDriveGate.explain(drive);
            // Before the native method extracts any FE. GUI and CC both use this entry point.
            cir.setReturnValue(WarpDriveGate.rejectedResult());
        }
    }

    @Inject(method = "executeWarp", at = @At(value = "INVOKE",
            target = "Ldev/waco0311/cosmowarp/block/entity/WarpDriveBlockEntity;getWarpPoints()Ljava/util/List;"),
            cancellable = true)
    private void morecosmonautics$recheckDeparture(CallbackInfo ci) {
        BlockEntity drive = (BlockEntity) (Object) this;
        if (WarpDriveGate.blocked(drive)) {
            // Native charge-target/effect cleanup has already run at this injection
            // point. Covers loaded charges and ships relocated while charging.
            chargeTicksRemaining = 0;
            drive.setChanged();
            syncToClient();
            WarpDriveGate.explain(drive);
            ci.cancel();
        }
    }
}
