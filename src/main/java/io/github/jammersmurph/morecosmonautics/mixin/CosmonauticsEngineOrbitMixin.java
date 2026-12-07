package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.compat.EngineOrbitHandoff;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.blocks.ThrustBehaviour", remap = false)
public abstract class CosmonauticsEngineOrbitMixin {
    @WrapOperation(method = "applyPhysicsForce", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;applyImpulseAtPoint(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V"))
    private void morecosmonautics$acceptedEngineTranslation(@Coerce Object handle, Vector3dc point,
            Vector3dc impulse, Operation<Void> original) {
        var capture = EngineOrbitHandoff.begin(handle, EngineOrbitHandoff.owner(this), null);
        original.call(handle, point, impulse);
        EngineOrbitHandoff.finish(capture);
    }
}
