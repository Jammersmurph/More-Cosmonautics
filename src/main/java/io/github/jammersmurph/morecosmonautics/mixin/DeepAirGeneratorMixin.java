package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.GravityCompartmentScanner;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.compat.cosmonauticsdeepair.util.GravityGeneratorBlockEntity", remap = false)
public abstract class DeepAirGeneratorMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private static void morecosmonautics$scanWithoutOxygen(Level level, BlockPos position,
            BlockState state, @Coerce Object generator, CallbackInfo ci) {
        GravityCompartmentScanner.tick((BlockEntity) generator);
    }

    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void morecosmonautics$releaseScanner(CallbackInfo ci) {
        GravityCompartmentScanner.release((BlockEntity) (Object) this);
    }
}
