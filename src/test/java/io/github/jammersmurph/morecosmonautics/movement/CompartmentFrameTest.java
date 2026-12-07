package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CompartmentFrameTest {
    @Test
    void uprightFloorIsNativeDown() {
        assertVector(new Vector3f(0, -1, 0), CompartmentFrame.down(new Quaternionf()));
    }

    @Test
    void quarterRollPullsTowardWallInsteadOfWorldFloor() {
        assertVector(new Vector3f(1, 0, 0),
                CompartmentFrame.down(new Quaternionf().rotateZ((float) (Math.PI / 2))));
    }

    @Test
    void invertedShipPullsUpInWorldCoordinates() {
        assertVector(new Vector3f(0, 1, 0),
                CompartmentFrame.down(new Quaternionf().rotateX((float) Math.PI)));
    }

    @Test
    void arbitraryTiltAndYawRoundTripToLocalFloor() {
        Quaternionf frame = new Quaternionf().rotateXYZ(1.3f, -2.1f, 0.8f);
        Vector3f down = CompartmentFrame.down(frame);
        assertEquals(1, down.length(), 1.0e-6);
        assertVector(new Vector3f(0, -1, 0), new Quaternionf(frame).invert().transform(down));
    }

    @Test
    void normalizationDoesNotMutateEntityDataOrMultiplyGravity() {
        Quaternionf source = new Quaternionf(0, 0, 2, 2);
        Quaternionf before = new Quaternionf(source);
        assertEquals(1, CompartmentFrame.down(source).length(), 1.0e-6);
        assertEquals(before, source);
        assertNotSame(source, CompartmentFrame.normalized(source));
    }

    @Test
    void invalidFramesDeclineInsteadOfInjectingNanPhysics() {
        assertNull(CompartmentFrame.normalized(null));
        assertNull(CompartmentFrame.down(new Quaternionf(0, 0, 0, 0)));
        assertNull(CompartmentFrame.down(new Quaternionf(Float.NaN, 0, 0, 1)));
        assertNull(CompartmentFrame.down(new Quaternionf(Float.POSITIVE_INFINITY, 0, 0, 1)));
    }

    @Test
    void landingOnRolledDeckDoesNotTurnGravityIntoSidewaysMotion() {
        Quaternionf frame = new Quaternionf().rotateZ((float) (Math.PI / 4));
        Vector3d gravity = new org.joml.Quaterniond(frame).normalize()
                .transform(new Vector3d(0, -0.0784, 0));
        // The old world-Y clear leaves X != 0, creating a deck-tangent slide.
        assertTrue(Math.abs(gravity.x) > 0.05);
        assertEquals(0, CompartmentFrame.land(gravity, frame).length(), 1.0e-12);
    }

    @Test
    void standingForManyTicksDoesNotAccumulateSlide() {
        for (float roll : new float[]{0, 0.3f, 0.8f, (float) Math.PI / 2, (float) Math.PI}) {
            Quaternionf frame = new Quaternionf().rotateXYZ(0.4f, -1.7f, roll);
            Vector3d down = new org.joml.Quaterniond(frame).normalize().transform(new Vector3d(0, -1, 0));
            Vector3d motion = new Vector3d();
            for (int tick = 0; tick < 500; tick++) {
                motion.add(new Vector3d(down).mul(0.0784));
                motion = CompartmentFrame.land(motion, frame);
            }
            assertEquals(0, motion.length(), 1.0e-10);
        }
    }

    @Test
    void landingPreservesDeckWalkingMomentumWithoutBraking() {
        Quaternionf frame = new Quaternionf().rotateXYZ(0.7f, -1.4f, 0.6f);
        var rotation = new org.joml.Quaterniond(frame).normalize();
        Vector3d walking = rotation.transform(new Vector3d(0.3, 0, -0.2));
        Vector3d incoming = new Vector3d(walking)
                .add(rotation.transform(new Vector3d(0, -0.08, 0)));
        Vector3d result = CompartmentFrame.land(incoming, frame);
        assertEquals(0, result.distance(walking), 1.0e-12);
    }

    @Test
    void landingDoesNotCancelJumpAwayFromDeck() {
        Quaternionf frame = new Quaternionf().rotateXYZ(1.2f, 0.6f, 1.8f);
        Vector3d jumping = new org.joml.Quaterniond(frame).normalize()
                .transform(new Vector3d(0.1, 0.42, 0));
        assertEquals(jumping, CompartmentFrame.land(jumping, frame));
    }

    @Test
    void landingCopiesInputAndDeclinesInvalidFrame() {
        Vector3d motion = new Vector3d(1, -2, 3);
        assertEquals(motion, CompartmentFrame.land(motion, null));
        assertNotSame(motion, CompartmentFrame.land(motion, null));
        CompartmentFrame.land(motion, new Quaternionf());
        assertEquals(new Vector3d(1, -2, 3), motion);
    }

    @Test
    void shipHeadingAloneDoesNotRotateBodyOrHitbox() {
        Quaternionf tilt = CompartmentFrame.tilt(new Quaternionf().rotateY(2.4f));
        assertEquals(1, Math.abs(tilt.w), 1.0e-6);
        assertVector(new Vector3f(1, 0, 0), tilt.transform(new Vector3f(1, 0, 0)));
    }

    @Test
    void swingOnlyBodyStillMatchesTiltedAndInvertedFloor() {
        for (Quaternionf frame : new Quaternionf[]{
                new Quaternionf().rotateXYZ(0.8f, 1.6f, -0.7f),
                new Quaternionf().rotateZ((float) Math.PI / 2),
                new Quaternionf().rotateX((float) Math.PI)}) {
            Vector3f actualUp = CompartmentFrame.tilt(frame).transform(new Vector3f(0, 1, 0));
            assertVector(CompartmentFrame.down(frame).negate(), actualUp);
            assertTrue(CompartmentFrame.aligned(new Vector3d(actualUp), frame));
        }
    }

    @Test
    void alignmentDoesNotApproveWorldUprightBodyOnTiltedDeck() {
        assertFalse(CompartmentFrame.aligned(new Vector3d(0, 1, 0),
                new Quaternionf().rotateZ((float) Math.PI / 4)));
        assertFalse(CompartmentFrame.aligned(new Vector3d(), new Quaternionf()));
        assertFalse(CompartmentFrame.aligned(new Vector3d(Double.NaN, 1, 0), new Quaternionf()));
    }

    private static Quaternionf tracedFloor() {
        Vector3f up = new Vector3f(-0.1242f, 0.01732f, 0.9921f).normalize();
        return new Quaternionf().rotationTo(new Vector3f(0, 1, 0), up);
    }

    @Test
    void worldAxisDeadzoneReproducesTheRecordedIdleCreep() {
        Quaternionf frame = tracedFloor();
        Vector3d gravity = new org.joml.Quaterniond(frame).normalize()
                .transform(new Vector3d(0, -0.0784000015258789, 0));
        assertTrue(Math.abs(gravity.y) < 0.003);
        Vector3d worldRounded = new Vector3d(gravity);
        worldRounded.y = 0; // Vanilla's per-world-axis cutoff discards part of local down.
        Vector3d leak = CompartmentFrame.land(worldRounded, frame);
        assertTrue(leak.length() > 0.0013 && leak.length() < 0.0014);
    }

    @Test
    void deckAxisDeadzonePreservesCompleteGravityVector() {
        Quaternionf frame = tracedFloor();
        Vector3d gravity = new org.joml.Quaterniond(frame).normalize()
                .transform(new Vector3d(0, -0.0784000015258789, 0));
        Vector3d rounded = CompartmentFrame.settle(gravity, frame, 0.003);
        assertEquals(0, rounded.distance(gravity), 1.0e-12);
        assertEquals(0, CompartmentFrame.land(rounded, frame).length(), 1.0e-12);
    }

    @Test
    void repeatedIdleContactsDoNotGenerateDeckTangentVelocity() {
        Quaternionf frame = tracedFloor();
        var rotation = new org.joml.Quaterniond(frame).normalize();
        Vector3d gravity = rotation.transform(new Vector3d(0, -0.0784000015258789, 0));
        Vector3d velocity = new Vector3d(gravity);
        for (int tick = 0; tick < 1000; tick++) {
            velocity = CompartmentFrame.settle(velocity, frame, 0.003);
            velocity = CompartmentFrame.land(velocity, frame);
            assertEquals(0, velocity.length(), 1.0e-10);
            velocity.mul(0.546, 0.98, 0.546).add(gravity);
        }
    }

    @Test
    void tinyWalkingMotionStillSettlesLikeVanillaButJumpMomentumSurvives() {
        Quaternionf frame = tracedFloor();
        var rotation = new org.joml.Quaterniond(frame).normalize();
        Vector3d motion = rotation.transform(new Vector3d(0.0025, 0.42, -0.001));
        Vector3d before = new Vector3d(motion);
        Vector3d settled = CompartmentFrame.settle(motion, frame, 0.003);
        assertEquals(0, settled.distance(rotation.transform(new Vector3d(0, 0.42, 0))), 1.0e-12);
        assertEquals(before, motion);
    }

    @Test
    void normalWalkingAndJumpingAreNotBraked() {
        Quaternionf frame = tracedFloor();
        Vector3d moving = new org.joml.Quaterniond(frame).normalize()
                .transform(new Vector3d(0.2, 0.42, -0.1));
        assertEquals(0, moving.distance(CompartmentFrame.settle(moving, frame, 0.003)), 1.0e-12);
    }

    private static void assertVector(Vector3f expected, Vector3f actual) {
        assertNotNull(actual);
        assertEquals(expected.x, actual.x, 1.0e-6);
        assertEquals(expected.y, actual.y, 1.0e-6);
        assertEquals(expected.z, actual.z, 1.0e-6);
    }
}
