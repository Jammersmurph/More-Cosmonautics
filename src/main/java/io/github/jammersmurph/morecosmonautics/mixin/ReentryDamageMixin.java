package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.GameplaySettings;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.physics.GlobalSpacePhysicsHandler", remap = false)
public abstract class ReentryDamageMixin {
    // Only these reentry call sites, not global fire immunity. Keep the parent
    // physics method running so its impulse and heat payloads remain native.
    @WrapOperation(method = {"lambda$applyReentryHeat$2", "applyFallingHeatDamage", "lambda$applyMaxQStress$1"},
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private static boolean morecosmonautics$gateReentryDamage(LivingEntity entity,
            DamageSource source, float amount, Operation<Boolean> original) {
        if (!entity.level().isClientSide() && GameplaySettings.DISABLE_REENTRY_DAMAGE.get()) {
            return false;
        }
        return original.call(entity, source, amount);
    }

    @WrapWithCondition(method = "applyFallingHeatDamage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setRemainingFireTicks(I)V"))
    private static boolean morecosmonautics$gateReentryIgnition(LivingEntity entity, int ticks) {
        return entity.level().isClientSide() || !GameplaySettings.DISABLE_REENTRY_DAMAGE.get();
    }

    // This server-only helper removes a random plot block, then explodes it.
    // Stop it BEFORE either operation. Do not cancel applyMaxQStress or the
    // surrounding physics callback: their heat payloads/flight behavior stay native.
    @Inject(method = "damageRandomShipBlock", at = @At("HEAD"), cancellable = true)
    private static void morecosmonautics$protectShip(CallbackInfo ci) {
        if (GameplaySettings.DISABLE_REENTRY_DAMAGE.get()) {
            ci.cancel();
        }
    }
}
