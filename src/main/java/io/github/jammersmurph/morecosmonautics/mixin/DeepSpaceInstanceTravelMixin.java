package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.TravelTimeScale;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies the configured travel time compression once per deep-space instance.
 *
 * <p>Only instances still using Cosmonautics' native default are changed, so a player's
 * explicit {@code /rn timescale} override is never overwritten. The universe layout,
 * planet radii, transition heights and thruster forces are untouched.</p>
 *
 * <p>Cosmonautics is a compile-only optional API dependency, so this handler reaches the
 * public instance API reflectively like the other compatibility bridges in this addon.</p>
 */
@Mixin(targets = "dev.devce.rocketnautics.content.orbit.DeepSpaceInstance", remap = false)
public abstract class DeepSpaceInstanceTravelMixin {
    @Unique
    private boolean morecosmonautics$travelTimescaleInitialized;

    @Inject(method = "tick", at = @At("HEAD"))
    private void morecosmonautics$applyTravelTimescale(MinecraftServer server, CallbackInfo ci) {
        if (morecosmonautics$travelTimescaleInitialized) {
            return;
        }
        morecosmonautics$travelTimescaleInitialized = true;

        try {
            Object position = getClass().getMethod("getPosition").invoke(this);
            Class<?> positionType = position.getClass();
            int current = (int) positionType.getMethod("getTimescale").invoke(position);
            int effective = TravelTimeScale.defaultedTimescale(
                    current, NavigationSettings.DEEP_SPACE_TRAVEL_TIMESCALE.get());
            if (effective != current) {
                positionType.getMethod("setTimescale", int.class).invoke(position, effective);
                getClass().getMethod("forceClientSync").invoke(this);
            }
        } catch (ReflectiveOperationException exception) {
            MoreCosmonautics.LOGGER.warn(
                    "Could not apply deep-space travel time compression; leaving native timescale unchanged",
                    exception);
        }
    }
}
