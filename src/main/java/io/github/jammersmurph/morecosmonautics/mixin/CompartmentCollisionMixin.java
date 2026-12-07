package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.jammersmurph.morecosmonautics.compat.ShipGravityCollision;
import io.github.jammersmurph.morecosmonautics.movement.FloorContactState;
import io.github.jammersmurph.morecosmonautics.movement.GravityTrace;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/**
 * Powered opt-in players retain Sable's actual rotated collision operations.
 * Player Tilt's normal world-gravity straightening remains untouched for everyone else.
 * No solver implementation, meshes, movement controller or collision data is copied.
 * Use a later injector order explicitly: the captured runtime class had Player
 * Tilt outside priority-900 wrappers, and its tilted branch never called through.
 * Changing mixin priority alone does not establish the required wrapper chain.
 */
@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision",
        remap = false, priority = 900)
public abstract class CompartmentCollisionMixin {
    @WrapOperation(method = "collide", order = 1500, at = @At(value = "INVOKE",
            target = "Lorg/joml/Vector3d;dot(Lorg/joml/Vector3dc;)D", ordinal = 0))
    private static double morecosmonautics$floorRelativeToBody(Vector3d normal, Vector3dc up,
            Operation<Double> original, @Local(argsOnly = true) Entity entity) {
        if (!ShipGravityCollision.owns(entity)) return original.call(normal, up);
        Vector3d floorUp = ShipGravityCollision.floorUp(entity);
        if (entity instanceof Player player && player.level().isClientSide()
                && player.isControlledByLocalInstance()) {
            ((FloorContactState) player).morecosmonautics$floorContact().record(normal, floorUp);
            if (GravityTrace.active(player)) {
                GravityTrace.record(player, "solver-contact", "normal=" + normal + " bodyUp=" + up
                        + " floorUp=" + floorUp + " bodyDot=" + normal.dot(up)
                        + " floorDot=" + normal.dot(floorUp));
            }
        }
        return normal.dot(floorUp);
    }

    @WrapOperation(method = "collide", order = 1500, at = @At(value = "INVOKE",
            target = "Lorg/joml/Vector3d;mul(DLorg/joml/Vector3d;)Lorg/joml/Vector3d;", ordinal = 1))
    private static Vector3d morecosmonautics$keepFloorNormal(Vector3d axis, double magnitude,
            Vector3d result, Operation<Vector3d> original, @Local(argsOnly = true) Entity entity) {
        if (!ShipGravityCollision.owns(entity)) return original.call(axis, magnitude, result);
        Vector3d floorUp = ShipGravityCollision.floorUp(entity);
        return floorUp.mul(result.dot(floorUp), result);
    }

    @WrapOperation(method = "collide", order = 1500, at = @At(value = "INVOKE",
            target = "Lorg/joml/Vector3d;normalize(D)Lorg/joml/Vector3d;"))
    private static Vector3d morecosmonautics$keepContactDepth(Vector3d normal, double depth,
            Operation<Vector3d> original, @Local(argsOnly = true) Entity entity) {
        return ShipGravityCollision.owns(entity) ? normal.normalize(depth) : original.call(normal, depth);
    }

    @WrapOperation(method = "collide", order = 1500, at = @At(value = "INVOKE",
            target = "Lorg/joml/Vector3d;mul(D)Lorg/joml/Vector3d;", ordinal = 0))
    private static Vector3d morecosmonautics$keepWallNormal(Vector3d normal, double magnitude,
            Operation<Vector3d> original, @Local(argsOnly = true) Entity entity) {
        return ShipGravityCollision.owns(entity) ? normal.mul(magnitude) : original.call(normal, magnitude);
    }

    @WrapOperation(method = "collide", order = 1500, at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/math/OrientedBoundingBox3d;sat(Ldev/ryanhcode/sable/api/math/OrientedBoundingBox3d;Ldev/ryanhcode/sable/api/math/OrientedBoundingBox3d;Lorg/joml/Vector3d;)Lorg/joml/Vector3d;"))
    private static Vector3d morecosmonautics$retainSolidContacts(@Coerce Object first, @Coerce Object second,
            Vector3d result, Operation<Vector3d> original, @Local(argsOnly = true) Entity entity) {
        if (ShipGravityCollision.owns(entity)) {
            Vector3d contact = ShipGravityCollision.nativeContact(first, second, result);
            if (contact != null) return contact;
        }
        return original.call(first, second, result);
    }
}
