package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.compat.EngineOrbitHandoff;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.propulsionteam.propulsionsimulated.content.thruster.SimulatedThrustAdapter", remap = false)
public abstract class PropulsionEngineOrbitMixin {
    @WrapMethod(method = "applyImpulseAtPoint(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lorg/joml/Vector3d;Lorg/joml/Vector3d;Lnet/minecraft/world/level/block/entity/BlockEntity;)V")
    private static void morecosmonautics$identifyEngine(@Coerce Object ship, Vector3d point,
            Vector3d impulse, BlockEntity engine, Operation<Void> original) {
        BlockEntity previous = EngineOrbitHandoff.queuedEngine(engine);
        try { original.call(ship, point, impulse, engine); }
        finally { EngineOrbitHandoff.queuedEngine(previous); }
    }

    @WrapOperation(method = "applyImpulseAtPoint(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lorg/joml/Vector3d;Lorg/joml/Vector3d;)V",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/physics/force/QueuedForceGroup;applyAndRecordPointForce(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V"))
    private static void morecosmonautics$recordAcceptedEngine(@Coerce Object group, Vector3dc point,
            Vector3dc impulse, Operation<Void> original, @Coerce Object ship, Vector3d submittedPoint, Vector3d submittedImpulse) {
        original.call(group, point, impulse);
        EngineOrbitHandoff.recordQueued(group, ship, impulse);
    }
}
