package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import io.github.jammersmurph.morecosmonautics.movement.VerticalControl;
import io.github.jammersmurph.morecosmonautics.movement.GravityTrace;
import io.github.jammersmurph.morecosmonautics.movement.CompartmentFrame;
import io.github.jammersmurph.morecosmonautics.movement.GravityState;
import io.github.jammersmurph.morecosmonautics.compat.ShipGravityCollision;
import org.joml.Vector3d;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LivingEntity.class, priority = 900)
public abstract class LivingEntityMovementMixin {
    @Inject(method = "travel", at = @At("HEAD"))
    private void morecosmonautics$verticalNudge(Vec3 travelInput, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        GravityTrace.travelStart(entity, travelInput);
        // Player motion is client-authoritative. Apply the nudge only on the
        // client so the server does not fight position packets with stale input.
        if (!entity.level().isClientSide() || !entity.isControlledByLocalInstance()
                || !SpaceMovement.isFloating(entity)) {
            return;
        }
        int vertical = VerticalControl.input(
                ((LivingEntityAccessor) entity).morecosmonautics$isJumping(),
                entity.isShiftKeyDown());
        if (vertical == 0) {
            return;
        }
        Vec3 movement = entity.getDeltaMovement();
        entity.setDeltaMovement(movement.x,
                VerticalControl.verticalSpeed(movement.y, vertical), movement.z);
    }

    @Inject(method = "travel", at = @At("RETURN"))
    private void morecosmonautics$resetFloatingFallDistance(Vec3 input, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        GravityTrace.record(entity, "travel-end", input);
        if (SpaceMovement.isFloating(entity)) {
            entity.resetFallDistance();
        }
    }

    @WrapOperation(method = "handleRelativeFrictionAndCalculateMovement",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void morecosmonautics$rebound(LivingEntity entity, MoverType type,
            Vec3 movement, Operation<Void> original) {
        boolean floating = SpaceMovement.isFloating(entity);
        Vec3 incoming = entity.getDeltaMovement();
        if (floating) {
            entity.resetFallDistance();
        }
        GravityTrace.record(entity, "move-before", movement);
        original.call(entity, type, movement);
        GravityTrace.record(entity, "move-after", movement);
        if (floating) {
            SpaceMovement.resolveCollision(entity, incoming);
        }
    }
    @ModifyConstant(method = "aiStep", constant = @Constant(doubleValue = 0.003), require = 3)
    private double morecosmonautics$keepSlowDrift(double threshold) {
        LivingEntity entity = (LivingEntity) (Object) this;
        boolean anchored = entity instanceof Player player && player.level().isClientSide()
                && player.isControlledByLocalInstance() && ShipGravityCollision.owns(player);
        // Anchored players still get the native deadzone below, but in deck axes.
        return SpaceMovement.isFloating(entity) || anchored ? 0.0 : threshold;
    }

    @WrapOperation(method = "aiStep", order = 1500, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V", ordinal = 0))
    private void morecosmonautics$settleInCompartmentFrame(LivingEntity entity,
            double x, double y, double z, Operation<Void> original) {
        if (entity instanceof Player player && player.level().isClientSide()
                && player.isControlledByLocalInstance() && ShipGravityCollision.owns(player)) {
            Vector3d result = CompartmentFrame.settle(new Vector3d(x, y, z),
                    ((GravityState) player).morecosmonautics$gravityFrame(), 0.003);
            GravityTrace.record(player, "deck-deadzone-before", result);
            player.setDeltaMovement(result.x, result.y, result.z);
            GravityTrace.record(player, "deck-deadzone-after", result);
        } else {
            original.call(entity, x, y, z);
        }
    }

    // Outer wrapper around the normal-air drag call that Cosmonautics/Deep Air
    // also wrap. In artificial gravity, use vanilla friction instead of vacuum drag.
    @WrapOperation(method = "travel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V", ordinal = 3))
    private void morecosmonautics$normalCompartmentDrag(LivingEntity entity,
            double x, double y, double z, Operation<Void> original) {
        if (entity instanceof Player player && SpaceMovement.hasArtificialGravity(player)) {
            GravityTrace.record(entity, "drag-before", new Vec3(x, y, z));
            entity.setDeltaMovement(x, y, z);
            GravityTrace.record(entity, "drag-after", new Vec3(x, y, z));
        } else {
            original.call(entity, x, y, z);
        }
    }
}
