package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3d;
import io.github.jammersmurph.morecosmonautics.movement.CompartmentFrame;
import io.github.jammersmurph.morecosmonautics.movement.GravityState;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Resolve Sable's public box test, without optional implementation types in our signatures. */
public final class ShipGravityCollision {
    private static MethodHandle sat;

    private ShipGravityCollision() {}

    public static boolean initialize() {
        try {
            Class<?> box = Class.forName("dev.ryanhcode.sable.api.math.OrientedBoundingBox3d");
            sat = MethodHandles.publicLookup().unreflect(
                    box.getMethod("sat", box, box, Vector3d.class))
                    .asType(MethodType.methodType(Vector3d.class, Object.class, Object.class, Vector3d.class));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Ship-local player gravity unavailable; retaining existing gravity", error);
            return false;
        }
    }

    public static boolean available() {
        return sat != null;
    }

    public static boolean owns(Entity entity) {
        return available() && entity instanceof Player player && SpaceMovement.usesShipGravity(player)
                && PlayerTiltGravity.ownsGravity(player);
    }

    public static Vector3d floorUp(Entity entity) {
        var down = CompartmentFrame.down(((GravityState) entity).morecosmonautics$gravityFrame());
        return new Vector3d(-down.x, -down.y, -down.z).normalize();
    }

    /** Keep the native SAT result, including floor, wall and ceiling contacts; never discard it. */
    public static Vector3d nativeContact(Object first, Object second, Vector3d result) {
        try {
            return (Vector3d) sat.invokeExact(first, second, result);
        } catch (Throwable error) {
            if (error instanceof VirtualMachineError fatal) throw fatal;
            sat = null; // Fail closed: subsequent player ticks/operations decline the feature.
            MoreCosmonautics.LOGGER.error("Ship-local collision API failed; disabling experimental integration", error);
            return null;
        }
    }
}
