package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.compat.EngineOrbitHandoff;
import io.github.jammersmurph.morecosmonautics.movement.EngineOrbitLedger;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.physics.force.ForceTotal", remap = false)
public abstract class EngineOrbitForceTotalMixin implements EngineOrbitLedger.Access {
    @Unique private final EngineOrbitLedger morecosmonautics$engines = new EngineOrbitLedger();
    @Override public EngineOrbitLedger morecosmonautics$orbitEngines() { return morecosmonautics$engines; }

    @Inject(method = "reset", at = @At("HEAD"))
    private void morecosmonautics$resetEngineLedger(CallbackInfo ci) { morecosmonautics$engines.clear(); }

    @WrapOperation(method = "applyForces", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;applyLinearAndAngularImpulse(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;Z)V"))
    private void morecosmonautics$transferAcceptedEngineTotal(@Coerce Object handle, Vector3dc linear,
            Vector3dc torque, boolean wake, Operation<Void> original) {
        EngineOrbitHandoff.applyQueued(handle, linear, torque, wake, morecosmonautics$engines.take(),
                (part, angular, wakeUp) -> original.call(handle, part, angular, wakeUp));
    }
}
