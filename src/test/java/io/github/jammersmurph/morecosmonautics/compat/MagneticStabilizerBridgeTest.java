package io.github.jammersmurph.morecosmonautics.compat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MagneticStabilizerBridgeTest {
    @Test
    void cancelsAllSpinWithoutChangingTranslationOrMutatingTheNativeSample() {
        var handle = new Handle();
        var sample = new Vector3d(handle.angular);
        var translation = new Vector3d(handle.linear);
        assertTrue(MagneticStabilizerBridge.haltRotation(handle));
        assertEquals(new Vector3d(), handle.angular);
        assertEquals(translation, handle.linear);
        assertEquals(sample, handle.lastSample);
        assertEquals(1, handle.writes);
        assertTrue(MagneticStabilizerBridge.haltRotation(handle));
        assertEquals(new Vector3d(), handle.angular); // Never restore old rotation.
    }

    @Test
    void invalidHandlesAndNonFiniteSpinRetainNativeHandling() {
        var handle = new Handle();
        handle.valid = false;
        assertFalse(MagneticStabilizerBridge.haltRotation(handle));
        handle.valid = true;
        handle.angular.set(Double.NaN, 0, 0);
        assertFalse(MagneticStabilizerBridge.haltRotation(handle));
        assertFalse(MagneticStabilizerBridge.haltRotation(null));
        assertEquals(0, handle.writes);
    }

    @Test
    void hookReplacesOnlyNativeCappedDampingInsideThePoweredServerCallback() throws Exception {
        String mixin = Files.readString(Path.of(
                "src/main/java/io/github/jammersmurph/morecosmonautics/mixin/MagneticStabilizerMixin.java"));
        assertTrue(mixin.contains("method = \"sable$physicsTick\""));
        assertTrue(mixin.contains("MAGNETIC_STABILIZERS_HALT_ROTATION.get()"));
        assertTrue(mixin.contains("applyAngularImpulse(Lorg/joml/Vector3dc;)V"));
        assertTrue(mixin.contains("original.call(handle, impulse)"));
        assertFalse(mixin.contains("setPos"));
        assertFalse(mixin.contains("setRotation"));
        assertFalse(mixin.contains("getLinearVelocity"));
    }

    public static class Handle {
        boolean valid = true;
        final Vector3d angular = new Vector3d(2, -3, 4);
        final Vector3d linear = new Vector3d(500, -12, 90);
        Vector3d lastSample;
        int writes;
        public boolean isValid() { return valid; }
        public Vector3d getAngularVelocity(Vector3d output) {
            lastSample = output.set(angular);
            return output;
        }
        public void addLinearAndAngularVelocity(Vector3dc translation, Vector3dc rotation) {
            writes++;
            linear.add(translation);
            angular.add(rotation);
        }
    }
}
