package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe native synchronous work before attempting unsafe changes to lighting/collision initialization. */
@Pseudo
@Mixin(targets = "dev.egg.SubLevelTemplate", remap = false)
public abstract class TransitionTimingMixin {
    @Unique private static final ThreadLocal<Long> morecosmonautics$saveStarted = new ThreadLocal<>();
    @Unique private static final ThreadLocal<Long> morecosmonautics$loadStarted = new ThreadLocal<>();

    @Inject(method = "save", at = @At("HEAD"))
    private static void morecosmonautics$beginSave(CallbackInfoReturnable<CompoundTag> ci) {
        morecosmonautics$saveStarted.set(System.nanoTime());
    }

    @Inject(method = "save", at = @At("RETURN"))
    private static void morecosmonautics$endSave(CallbackInfoReturnable<CompoundTag> ci) {
        Long start = morecosmonautics$saveStarted.get();
        morecosmonautics$saveStarted.remove();
        if (start != null && System.nanoTime() - start >= 100_000_000L) {
            MoreCosmonautics.LOGGER.warn("Native ship transfer serialization took {} ms for {} chunks",
                    (System.nanoTime() - start) / 1_000_000,
                    ci.getReturnValue().getCompound("chunks").getAllKeys().size());
        }
    }

    @Inject(method = "load", at = @At("HEAD"))
    private static void morecosmonautics$beginLoad(CallbackInfo ci) {
        morecosmonautics$loadStarted.set(System.nanoTime());
    }

    @Inject(method = "load", at = @At("RETURN"))
    private static void morecosmonautics$endLoad(CallbackInfo ci) {
        Long start = morecosmonautics$loadStarted.get();
        morecosmonautics$loadStarted.remove();
        if (start != null && System.nanoTime() - start >= 100_000_000L) {
            MoreCosmonautics.LOGGER.warn("Native ship transfer reconstruction (lighting/entities/physics) took {} ms",
                    (System.nanoTime() - start) / 1_000_000);
        }
    }
}
