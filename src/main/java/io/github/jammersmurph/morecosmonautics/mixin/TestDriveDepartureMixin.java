package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.jammersmurph.morecosmonautics.compat.WarpDriveGate;
import io.github.jammersmurph.morecosmonautics.warp.WarpArrival;
import org.joml.Vector3d;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.waco0311.cosmowarp.block.entity.TestDriveBlockEntity", remap = false)
public abstract class TestDriveDepartureMixin {
    // Mutually exclusive upstream call sites; do not bypass SafeWarp's own recovery.
    @Group(name = "morecosmonautics$arrivalHeight", min = 1, max = 1)
    @ModifyArg(method = "executeFire", at = @At(value = "INVOKE",
            target = "Ldev/egg/SubLevelWarper;WarpSubLevel(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lnet/minecraft/world/level/Level;Lorg/joml/Vector3d;)I"),
            index = 2, require = 0, expect = 0)
    private Vector3d morecosmonautics$globalArrivalHeight(Vector3d destination) {
        return WarpArrival.destination(destination);
    }

    @Group(name = "morecosmonautics$arrivalHeight", min = 1, max = 1)
    @ModifyArg(method = "executeFire", at = @At(value = "INVOKE",
            target = "Ldev/waco0311/cosmowarp/util/SafeWarp;warp(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lnet/minecraft/server/level/ServerLevel;Lorg/joml/Vector3d;)V"),
            index = 2, require = 0, expect = 0)
    private Vector3d morecosmonautics$safeWarpArrivalHeight(Vector3d destination) {
        return WarpArrival.destination(destination);
    }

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
