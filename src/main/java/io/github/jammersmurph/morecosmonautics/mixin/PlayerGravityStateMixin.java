package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.movement.GravityState;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerGravityStateMixin implements GravityState {
    @Unique
    private static final EntityDataAccessor<Boolean> MORECOSMONAUTICS_GRAVITY =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.BOOLEAN);

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void morecosmonautics$defineGravity(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(MORECOSMONAUTICS_GRAVITY, false);
    }

    @Override
    public boolean morecosmonautics$hasArtificialGravity() {
        return ((Player) (Object) this).getEntityData().get(MORECOSMONAUTICS_GRAVITY);
    }

    @Override
    public void morecosmonautics$setArtificialGravity(boolean active) {
        ((Player) (Object) this).getEntityData().set(MORECOSMONAUTICS_GRAVITY, active);
    }

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$floatingPose(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        if (SpaceMovement.isFloating(player)) {
            // Change the body pose, not the swimming flag or the player's controls.
            player.setPose(net.minecraft.world.entity.Pose.SWIMMING);
            ci.cancel();
        }
    }
}
