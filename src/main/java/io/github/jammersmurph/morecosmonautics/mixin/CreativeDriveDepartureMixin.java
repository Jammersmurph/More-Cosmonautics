package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.WarpDriveGate;
import io.github.jammersmurph.morecosmonautics.warp.WarpArrival;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.waco0311.cosmowarp.block.entity.CreativeDriveBlockEntity", remap = false)
public abstract class CreativeDriveDepartureMixin {
    @Inject(method = "go", at = @At(value = "INVOKE",
            target = "Ldev/waco0311/cosmowarp/block/entity/CreativeDriveBlockEntity;findServerSubLevel()Ldev/ryanhcode/sable/sublevel/ServerSubLevel;"),
            cancellable = true)
    private void morecosmonautics$requireDeepSpace(Player player, CallbackInfoReturnable<Object> cir) {
        // Native server, creative-mode, and target-confirmation checks run first.
        BlockEntity drive = (BlockEntity) (Object) this;
        if (WarpDriveGate.blocked(drive)) {
            WarpDriveGate.explain(drive);
            cir.setReturnValue(WarpDriveGate.rejectedCreativeWarp());
        }
    }

    @ModifyArg(method = "go", at = @At(value = "INVOKE",
            target = "Ldev/waco0311/cosmowarp/util/SafeWarp;warp(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lnet/minecraft/server/level/ServerLevel;Lorg/joml/Vector3d;)V"),
            index = 2)
    private Vector3d morecosmonautics$globalArrivalHeight(Vector3d destination) {
        return WarpArrival.destination(destination);
    }
}
