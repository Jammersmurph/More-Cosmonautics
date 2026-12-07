package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.WarpDriveGate;
import io.github.jammersmurph.morecosmonautics.warp.WarpArrival;
import org.joml.Vector3d;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.waco0311.cosmowarp.block.entity.WarpDriveBlockEntity", remap = false)
public abstract class WarpDriveDepartureMixin {
    @ModifyArg(method = "executeWarp", at = @At(value = "INVOKE",
            target = "Ldev/egg/SubLevelWarper;WarpSubLevel(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lnet/minecraft/world/level/Level;Lorg/joml/Vector3d;)I"),
            index = 2)
    private Vector3d morecosmonautics$globalArrivalHeight(Vector3d destination) {
        return WarpArrival.destination(destination);
    }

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
