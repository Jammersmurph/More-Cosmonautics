package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.TravelTimeBridge;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridge;
import io.github.jammersmurph.morecosmonautics.compat.ShipCruiseBridge;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps addon-owned clocks native after retiring automatic time acceleration.
 *
 * <p>Only addon-owned clocks are changed, so a player's explicit
 * {@code /rn timescale} override is never overwritten. The universe layout,
 * planet radii, transition heights and thruster forces are untouched.</p>
 *
 * <p>Cosmonautics is a compile-only optional API dependency, so this handler reaches the
 * public instance API reflectively like the other compatibility bridges in this addon.</p>
 */
@Mixin(targets = "dev.devce.rocketnautics.content.orbit.DeepSpaceInstance", remap = false)
public abstract class DeepSpaceInstanceTravelMixin {
    @Unique
    private boolean morecosmonautics$travelTimescaleFailed;

    @Inject(method = "tick", at = @At("HEAD"))
    private void morecosmonautics$sampleBeforeNativePhysics(MinecraftServer server, CallbackInfo ci) {
        CruiseBridge.captureImpulseBaseline(this);
    }

    // After pending engine impulses have updated the controlling frame, before orbital propagation.
    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Ldev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition;propagate(Ldev/devce/rocketnautics/content/orbit/universe/UniverseDefinition;)Ldev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition;"))
    private void morecosmonautics$applyTravelTimescale(MinecraftServer server, CallbackInfo ci) {
        try {
            // Ignore legacy config values (including existing installations still set to 20).
            // Explicit native commands retain ownership and are never forcibly reset.
            if (!morecosmonautics$travelTimescaleFailed) TravelTimeBridge.keepNativeClock(this);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            morecosmonautics$travelTimescaleFailed = true;
            try {
                TravelTimeBridge.restore(this);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError restoreFailure) {
                exception.addSuppressed(restoreFailure);
            }
            MoreCosmonautics.LOGGER.warn(
                    "Could not apply deep-space travel time compression; automatic compression disabled for this instance",
                    exception);
        }
        ShipCruiseBridge.refresh(this, server);
        CruiseBridge.prepare(this, NavigationSettings.DISTANCE_COMPRESSION.get(),
                NavigationSettings.OFF_COURSE_SPEED_LIMIT.get(), NavigationSettings.ORBITAL_HEIGHT_LIMIT.get());
    }

    @Inject(method = "tick", at = @At(value = "INVOKE",
            target = "Ldev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition;propagate(Ldev/devce/rocketnautics/content/orbit/universe/UniverseDefinition;)Ldev/devce/rocketnautics/content/orbit/universe/DeepSpacePosition;",
            shift = At.Shift.AFTER))
    private void morecosmonautics$syncMetric(MinecraftServer server, CallbackInfo ci) {
        // Also check after travel, before native reentry can transfer the arriving ship.
        ShipCruiseBridge.refresh(this, server);
        CruiseBridge.synchronize(this);
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void morecosmonautics$saveAnchor(CallbackInfoReturnable<CompoundTag> cir) {
        CruiseBridge.save(this, cir.getReturnValue());
    }

    @Inject(method = "<init>(Ldev/devce/rocketnautics/content/orbit/DeepSpaceData;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("TAIL"))
    private void morecosmonautics$loadAnchor(@org.spongepowered.asm.mixin.injection.Coerce Object manager,
            CompoundTag tag, CallbackInfo ci) {
        CruiseBridge.load(this, tag);
    }
}
