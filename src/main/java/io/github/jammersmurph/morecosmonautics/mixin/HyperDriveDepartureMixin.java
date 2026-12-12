package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.WarpDriveGate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.waco0311.cosmowarp.block.entity.HyperDriveBlockEntity", remap = false)
public abstract class HyperDriveDepartureMixin {
    @Shadow
    private boolean chargeExiting;

    @Shadow
    public abstract boolean inHyperspace();

    @Shadow
    private void cancelCharge(ServerLevel level) {
        throw new AssertionError("shadow");
    }

    @Inject(method = "beginJump", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$gateHyperspaceEntry(CallbackInfoReturnable<Object> cir) {
        BlockEntity drive = (BlockEntity) (Object) this;
        if (!inHyperspace() && WarpDriveGate.blocked(drive)) {
            WarpDriveGate.explain(drive);
            cir.setReturnValue(WarpDriveGate.rejectedHyperJump());
        }
    }

    @Inject(method = "executeJump", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$recheckHyperspaceEntry(ServerLevel level, CallbackInfo ci) {
        BlockEntity drive = (BlockEntity) (Object) this;
        boolean exiting = inHyperspace();
        boolean blocked = !exiting && WarpDriveGate.blocked(drive);
        // A charge moved between dimensions may no longer match its original direction.
        if (blocked || exiting != chargeExiting) {
            cancelCharge(level);
            drive.setChanged();
            if (blocked) WarpDriveGate.explain(drive);
            ci.cancel();
        }
    }
}
