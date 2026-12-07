package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CompartmentCollisionTest {
    @Test
    void floorWrappersExplicitlyApplyAfterNativeWorldGravityWrappers() {
        int wrappers = 0;
        for (var method : CompartmentCollisionMixin.class.getDeclaredMethods()) {
            var annotation = method.getAnnotation(WrapOperation.class);
            if (annotation == null) continue;
            assertEquals(1500, annotation.order(), "Must wrap Player Tilt's order-1000 replacement: " + method);
            wrappers++;
        }
        assertEquals(5, wrappers, "All contact wrappers must have explicit outer ordering");
    }

    @Test
    void inactiveCollisionHooksDelegateWithoutTouchingNativeOperations() throws Exception {
        Vector3d normal = new Vector3d(0.2, 0.6, -0.4);
        Vector3d originalNormal = new Vector3d(normal);
        Vector3d up = new Vector3d(0, 1, 0);
        Vector3d result = new Vector3d(7, 8, 9);
        boolean[] called = {false};
        Operation<Vector3d> nativeVector = args -> { called[0] = true; return result; };

        var dot = CompartmentCollisionMixin.class.getDeclaredMethod(
                "morecosmonautics$floorRelativeToBody", Vector3d.class, Vector3dc.class, Operation.class, Entity.class);
        dot.setAccessible(true);
        assertEquals(0.123, (Double) dot.invoke(null, normal, up, (Operation<Double>) args -> 0.123, null));

        var floor = CompartmentCollisionMixin.class.getDeclaredMethod(
                "morecosmonautics$keepFloorNormal", Vector3d.class, double.class, Vector3d.class,
                Operation.class, Entity.class);
        floor.setAccessible(true);
        assertSame(result, floor.invoke(null, normal, 0.3, result, nativeVector, null));
        assertTrue(called[0]);

        for (String name : new String[]{"morecosmonautics$keepContactDepth", "morecosmonautics$keepWallNormal"}) {
            called[0] = false;
            var method = CompartmentCollisionMixin.class.getDeclaredMethod(name, Vector3d.class, double.class,
                    Operation.class, Entity.class);
            method.setAccessible(true);
            assertSame(result, method.invoke(null, normal, 0.3, nativeVector, null));
            assertTrue(called[0]);
        }
        var sat = CompartmentCollisionMixin.class.getDeclaredMethod("morecosmonautics$retainSolidContacts",
                Object.class, Object.class, Vector3d.class, Operation.class, Entity.class);
        sat.setAccessible(true);
        called[0] = false;
        assertSame(result, sat.invoke(null, new Object(), new Object(), result, nativeVector, null));
        assertTrue(called[0]);
        assertEquals(originalNormal, normal, "Disabled hooks must not change contact vectors");
        assertEquals(new Vector3d(7, 8, 9), result);
    }
}
