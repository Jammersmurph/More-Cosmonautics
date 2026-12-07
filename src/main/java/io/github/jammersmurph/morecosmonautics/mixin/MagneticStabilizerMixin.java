package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.GameplaySettings;
import io.github.jammersmurph.morecosmonautics.compat.MagneticStabilizerBridge;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.blocks.MagneticStabilizerBlockEntity", remap = false)
public abstract class MagneticStabilizerMixin {
    // Native server physicsTick has already checked power and positive mass.
    // Its small-spin branch already cancels angular velocity exactly; replace only capped damping.
    @WrapOperation(method = "sable$physicsTick", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;applyAngularImpulse(Lorg/joml/Vector3dc;)V"))
    private void morecosmonautics$haltInsteadOfDamping(@Coerce Object handle, Vector3dc impulse,
            Operation<Void> original) {
        if (GameplaySettings.MAGNETIC_STABILIZERS_HALT_ROTATION.get()
                && MagneticStabilizerBridge.haltRotation(handle)) return;
        original.call(handle, impulse);
    }
}
