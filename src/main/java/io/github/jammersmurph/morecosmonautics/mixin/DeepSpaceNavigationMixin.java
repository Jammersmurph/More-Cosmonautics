package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.CruiseBridge;
import io.github.jammersmurph.morecosmonautics.compat.ShipCruiseBridge;
import io.github.jammersmurph.morecosmonautics.brake.OrbitalBrakeController;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep navigation read-only; only explicitly powered brake blocks alter movement. */
@Mixin(targets = "dev.devce.rocketnautics.content.orbit.DeepSpaceInstance", remap = false)
public abstract class DeepSpaceNavigationMixin {
    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Ldev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition;propagate(Ldev/devce/rocketnautics/content/orbit/universe/UniverseDefinition;)Ldev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition;"))
    private void morecosmonautics$sampleNavigation(MinecraftServer server, CallbackInfo ci) {
        CruiseBridge.prepare(this);
        ShipCruiseBridge.refresh(this, server);
        OrbitalBrakeController.applyInInstance(this, server);
        CruiseBridge.synchronize(this);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Ldev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition;propagate(Ldev/devce/rocketnautics/content/orbit/universe/UniverseDefinition;)Ldev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition;",
            shift = At.Shift.AFTER))
    private void morecosmonautics$completeArrivingCourse(MinecraftServer server, CallbackInfo ci) {
        ShipCruiseBridge.refresh(this, server);
        CruiseBridge.synchronize(this);
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void morecosmonautics$saveNavigation(CallbackInfoReturnable<CompoundTag> cir) {
        CruiseBridge.save(this, cir.getReturnValue());
    }

    @Inject(method = "<init>(Ldev/devce/rocketnautics/content/orbit/DeepSpaceData;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("TAIL"))
    private void morecosmonautics$loadNavigation(@Coerce Object manager, CompoundTag tag, CallbackInfo ci) {
        CruiseBridge.load(this, tag);
    }
}
