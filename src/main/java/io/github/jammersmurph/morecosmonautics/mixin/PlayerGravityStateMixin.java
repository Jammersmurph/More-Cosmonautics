package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.movement.GravityState;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import io.github.jammersmurph.morecosmonautics.compat.PlayerTiltGravity;
import io.github.jammersmurph.morecosmonautics.movement.GravityPoseHandoff;
import net.minecraft.world.entity.Pose;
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
    private static final EntityDataAccessor<java.util.Optional<java.util.UUID>> MORECOSMONAUTICS_GRAVITY_SHIP =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.OPTIONAL_UUID);
    @Unique
    private static final EntityDataAccessor<Boolean> MORECOSMONAUTICS_GRAVITY =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.BOOLEAN);
    @Unique
    private static final EntityDataAccessor<org.joml.Quaternionf> MORECOSMONAUTICS_GRAVITY_FRAME =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.QUATERNION);
    @Unique
    private static final EntityDataAccessor<Boolean> MORECOSMONAUTICS_SHIP_GRAVITY =
            SynchedEntityData.defineId(Player.class, EntityDataSerializers.BOOLEAN);
    @Unique
    private final GravityPoseHandoff morecosmonautics$poseHandoff = new GravityPoseHandoff();

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void morecosmonautics$defineGravity(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(MORECOSMONAUTICS_GRAVITY, false);
        builder.define(MORECOSMONAUTICS_GRAVITY_FRAME, new org.joml.Quaternionf());
        builder.define(MORECOSMONAUTICS_SHIP_GRAVITY, false);
        builder.define(MORECOSMONAUTICS_GRAVITY_SHIP, java.util.Optional.empty());
    }

    @Override
    public java.util.UUID morecosmonautics$gravityShip() {
        return ((Player) (Object) this).getEntityData().get(MORECOSMONAUTICS_GRAVITY_SHIP).orElse(null);
    }

    @Override
    public void morecosmonautics$setGravityShip(java.util.UUID ship) {
        ((Player) (Object) this).getEntityData().set(MORECOSMONAUTICS_GRAVITY_SHIP, java.util.Optional.ofNullable(ship));
    }

    @Override
    public boolean morecosmonautics$hasArtificialGravity() {
        return ((Player) (Object) this).getEntityData().get(MORECOSMONAUTICS_GRAVITY);
    }

    @Override
    public void morecosmonautics$setArtificialGravity(boolean active) {
        ((Player) (Object) this).getEntityData().set(MORECOSMONAUTICS_GRAVITY, active);
    }

    @Override
    public org.joml.Quaternionf morecosmonautics$gravityFrame() {
        // Never expose the mutable value owned by SynchedEntityData.
        return new org.joml.Quaternionf(((Player) (Object) this).getEntityData()
                .get(MORECOSMONAUTICS_GRAVITY_FRAME));
    }

    @Override
    public void morecosmonautics$setGravityFrame(org.joml.Quaternionf frame) {
        ((Player) (Object) this).getEntityData().set(MORECOSMONAUTICS_GRAVITY_FRAME,
                frame == null ? new org.joml.Quaternionf() : new org.joml.Quaternionf(frame));
        morecosmonautics$setArtificialGravity(frame != null);
    }

    @Override
    public boolean morecosmonautics$shipGravityEnabled() {
        return ((Player) (Object) this).getEntityData().get(MORECOSMONAUTICS_SHIP_GRAVITY);
    }

    @Override
    public void morecosmonautics$setShipGravityEnabled(boolean enabled) {
        ((Player) (Object) this).getEntityData().set(MORECOSMONAUTICS_SHIP_GRAVITY, enabled);
    }

    @Override
    public boolean morecosmonautics$gravityPosePending() {
        return morecosmonautics$poseHandoff.pending(morecosmonautics$shipGravityEnabled());
    }

    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$floatingPose(CallbackInfo ci) {
        Player player = (Player) (Object) this;
        boolean shipGravity = SpaceMovement.usesShipGravity(player) && PlayerTiltGravity.ownsGravity(player);
        if (morecosmonautics$poseHandoff.holdCompact(shipGravity, shipGravity && PlayerTiltGravity.aligned(player))) {
            // Rotate the compact floating body first. Only then let vanilla/
            // Player Tilt perform their normal collision-checked pose expansion.
            // Never move the player to make a standing hitbox fit.
            player.setPose(Pose.SWIMMING);
            ci.cancel();
            return;
        }
        if (SpaceMovement.isFloating(player)) {
            // Change the body pose, not the swimming flag or the player's controls.
            player.setPose(net.minecraft.world.entity.Pose.SWIMMING);
            ci.cancel();
        }
    }
}
