package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.movement.TransitionRiders;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.physics.SpaceTransitionHandler", remap = false)
public abstract class PlanetTransitionRidersMixin {
    @WrapOperation(method = {"exitDeepSpace", "lambda$init$2"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V"))
    private static void morecosmonautics$captureSeat(ServerPlayer player, ServerLevel destination,
            double x, double y, double z, float yaw, float pitch, Operation<Void> original) {
        TransitionRiders.teleport(player, destination, () -> original.call(player, destination, x, y, z, yaw, pitch));
    }

    @WrapOperation(method = {"lambda$exitDeepSpace$4", "lambda$init$1"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;startRiding(Lnet/minecraft/world/entity/Entity;Z)Z"))
    private static boolean morecosmonautics$deferMissingSeat(ServerPlayer player, Entity seat,
            boolean force, Operation<Boolean> original) {
        return TransitionRiders.restoreNative(player, seat, () -> original.call(player, seat, force));
    }
}
