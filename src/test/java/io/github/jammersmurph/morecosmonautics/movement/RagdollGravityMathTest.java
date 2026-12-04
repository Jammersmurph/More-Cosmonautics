package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RagdollGravityMathTest {
    @Test
    void naturalPlanetGravityIsNotAddedTwiceAndDeepSpaceRemainsWeightless() {
        for (double g : new double[]{0, -1.62, -3.71, -11, -24.79}) {
            var gravity = new Vector3d(0, g, 0);
            assertEquals(new Vector3d(), RagdollGravityMath.impulse(gravity, gravity, 10, 0.05, new Quaterniond()));
        }
    }

    @Test
    void artificialGravityReplacesNativeContributionRatherThanStacking() {
        var delta = RagdollGravityMath.impulse(new Vector3d(0, -11, 0), new Vector3d(0, -2, 0),
                10, 0.05, new Quaterniond());
        assertEquals(new Vector3d(0, -4.5, 0), delta);
        assertEquals(new Vector3d(0, 1, 0), RagdollGravityMath.impulse(new Vector3d(), new Vector3d(0, -2, 0),
                10, 0.05, new Quaterniond()));
    }

    @Test
    void rotatedLimbAndHostFloorProduceCorrectWorldAccelerationWithoutTorque() {
        var host = new Quaterniond().rotateZ(Math.PI / 2);
        var limb = new Quaterniond().rotateXYZ(0.7, -1.2, 0.4);
        var desired = host.transform(new Vector3d(0, -11, 0));
        var localImpulse = RagdollGravityMath.impulse(desired, new Vector3d(), 4, 0.05, limb);
        var actual = limb.transform(localImpulse);
        var expected = new Vector3d(desired).mul(0.2);
        assertEquals(expected.x, actual.x, 1e-10);
        assertEquals(expected.y, actual.y, 1e-10);
        assertEquals(expected.z, actual.z, 1e-10);
    }

    @Test
    void allLimbMassesAndPhysicsSubstepsReceiveTheSameAcceleration() {
        for (double mass : new double[]{0.2, 1, 5, 80}) {
            for (int substeps : new int[]{1, 2, 4, 10}) {
                var impulse = RagdollGravityMath.impulse(new Vector3d(0, -11, 0), new Vector3d(), mass,
                        0.05 / substeps, new Quaterniond());
                assertEquals(-11 * 0.05, impulse.y / mass * substeps, 1e-12);
            }
        }
    }

    @Test
    void invalidMassTimestepOrOrientationCannotInjectMomentum() {
        for (double mass : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertEquals(new Vector3d(), RagdollGravityMath.impulse(new Vector3d(0, -11, 0), new Vector3d(),
                    mass, 0.05, new Quaterniond()));
        }
        for (double dt : new double[]{0, -0.1, 100, Double.NaN}) {
            assertEquals(new Vector3d(), RagdollGravityMath.impulse(new Vector3d(0, -11, 0), new Vector3d(),
                    10, dt, new Quaterniond()));
        }
        assertEquals(new Vector3d(), RagdollGravityMath.impulse(new Vector3d(0, -11, 0), new Vector3d(),
                10, 0.05, new Quaterniond(0, 0, 0, 0)));
    }
}
