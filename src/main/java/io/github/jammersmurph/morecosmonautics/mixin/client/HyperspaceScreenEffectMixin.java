package io.github.jammersmurph.morecosmonautics.mixin.client;

import io.github.jammersmurph.morecosmonautics.client.HyperspaceSky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.waco0311.cosmowarp.client.render.HyperspaceGLRenderer", remap = false)
public abstract class HyperspaceScreenEffectMixin {
    @Inject(method = "renderIfActive", at = @At("HEAD"), cancellable = true, require = 0)
    private static void morecosmonautics$useWorldSky(CallbackInfo ci) {
        if (HyperspaceSky.replaceNativeEffect()) {
            ci.cancel();
        }
    }
}
