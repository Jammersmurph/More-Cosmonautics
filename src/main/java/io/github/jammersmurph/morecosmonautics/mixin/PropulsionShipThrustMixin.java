package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.jammersmurph.morecosmonautics.compat.ShipThrustBoost;
import io.github.jammersmurph.morecosmonautics.compat.CruiseEngineHandoff;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Coerce;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.At;
import org.joml.Vector3dc;

@Pseudo
@Mixin(targets = "dev.propulsionteam.propulsionsimulated.content.thruster.SimulatedThrustAdapter", remap = false)
public abstract class PropulsionShipThrustMixin {
    // Only the engine-bearing overload, once; native cap/core/force-group/drag bookkeeping stays in charge.
    @WrapMethod(method = "applyImpulseAtPoint(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lorg/joml/Vector3d;Lorg/joml/Vector3d;Lnet/minecraft/world/level/block/entity/BlockEntity;)V")
    private static void morecosmonautics$boostPropulsionImpulse(@Coerce Object ship, Vector3d point,
            Vector3d impulse, BlockEntity engine, Operation<Void> original) {
        BlockEntity previous = CruiseEngineHandoff.queuedEngine(engine);
        try { original.call(ship, point, ShipThrustBoost.scaleMutable(impulse, engine), engine); }
        finally { CruiseEngineHandoff.queuedEngine(previous); }
    }

    @WrapOperation(method = "applyImpulseAtPoint(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lorg/joml/Vector3d;Lorg/joml/Vector3d;)V",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/api/physics/force/QueuedForceGroup;applyAndRecordPointForce(Lorg/joml/Vector3dc;Lorg/joml/Vector3dc;)V"))
    private static void morecosmonautics$acceptedEngineQueue(@Coerce Object group, Vector3dc point,
            Vector3dc impulse, com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original,
            @Coerce Object ship, Vector3d submittedPoint, Vector3d submittedImpulse) {
        original.call(group, point, impulse);
        CruiseEngineHandoff.recordQueued(group, ship, impulse);
    }
}
