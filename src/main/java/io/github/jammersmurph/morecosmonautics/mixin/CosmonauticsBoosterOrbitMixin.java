package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.compat.EngineOrbitHandoff;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.blocks.BoosterThrusterBlockEntity", remap = false)
public abstract class CosmonauticsBoosterOrbitMixin {
    @WrapOperation(method = "sable$physicsTick", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/physics/handle/RigidBodyHandle;applyImpulseAtPoint(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V"))
    private void morecosmonautics$acceptedBoosterTranslation(@Coerce Object handle, Vector3dc point,
            Vector3dc impulse, Operation<Void> original) {
        var capture = EngineOrbitHandoff.begin(handle, (BlockEntity) (Object) this, null);
        original.call(handle, point, impulse);
        EngineOrbitHandoff.finish(capture);
    }
}
