package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.jammersmurph.morecosmonautics.warp.KineticRelocation;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.egg.SubLevelTemplate", remap = false)
public abstract class SubLevelKineticTransferMixin {
    // After native fixers, before BOTH immediate loading and keepPacked storage.
    // Non-kinetic block entities ignore the marker and don't write it back.
    @ModifyExpressionValue(method = "load", at = @At(value = "INVOKE",
            target = "Ldev/egg/registries/BlockEntityRegistry;modifyNBT(Ldev/egg/registries/BlockEntityRegistry$BlockEntityInfo;)Lnet/minecraft/nbt/CompoundTag;"))
    private static CompoundTag morecosmonautics$markRelocated(CompoundTag tag) {
        return KineticRelocation.markMoved(tag);
    }
}
