package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.ShipThrustBoost;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.compat.CruiseEngineHandoff;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.blocks.ThrustBehaviour", remap = false)
public abstract class CosmonauticsShipThrustMixin {
    @WrapOperation(method = "applyPhysicsForce", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;applyImpulseAtPoint(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V"))
    private void morecosmonautics$engineImpulse(@Coerce Object handle, Vector3dc point,
            Vector3dc impulse, Operation<Void> original) {
        var engine = ShipThrustBoost.owner(this);
        Vector3dc scaled = ShipThrustBoost.scale(impulse, engine);
        var capture = CruiseEngineHandoff.begin(handle, engine, null);
        original.call(handle, point, scaled);
        CruiseEngineHandoff.finish(capture);
    }
}
