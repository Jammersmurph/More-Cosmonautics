package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrientationMathTest {
    private static void sameDirection(Vector3f expected, Vector3f actual) {
        assertEquals(expected.x, actual.x, 1.0e-4);
        assertEquals(expected.y, actual.y, 1.0e-4);
        assertEquals(expected.z, actual.z, 1.0e-4);
    }

    private static void sameFrame(Quaternionf expected, Quaternionf actual) {
        for (Vector3f axis : new Vector3f[]{
                new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1)}) {
            sameDirection(expected.transform(new Vector3f(axis)), actual.transform(new Vector3f(axis)));
        }
    }

    @Test
    void flightCoordinatesAgreeWithVanillaYawAndPitch() {
        sameDirection(new Vector3f(0, 0, 1), OrientationMath.forward(OrientationMath.vanilla(0, 0)));
        sameDirection(new Vector3f(-1, 0, 0), OrientationMath.forward(OrientationMath.vanilla(90, 0)));
        sameDirection(new Vector3f(0, -1, 0), OrientationMath.forward(OrientationMath.vanilla(0, 90)));
    }

    @Test
    void pitchContinuesPastVerticalInsteadOfClamping() {
        Quaternionf frame = OrientationMath.turn(new Quaternionf(), 0, 120);
        assertTrue(OrientationMath.forward(frame).z < 0);
        assertTrue(frame.transform(new Vector3f(0, 1, 0)).y < 0);
    }

    @Test
    void completeLoopReturnsToOriginalFrame() {
        Quaternionf frame = new Quaternionf();
        for (int i = 0; i < 360; i++) {
            frame = OrientationMath.turn(frame, 0, 1);
        }
        sameFrame(new Quaternionf(), frame);
    }

    @Test
    void rolledMousePitchUsesLocalAxes() {
        Quaternionf rolled = new Quaternionf().rotateZ((float) Math.PI / 2);
        Vector3f direction = OrientationMath.forward(OrientationMath.turn(rolled, 0, 30));
        assertTrue(Math.abs(direction.x) > 0.4);
        assertEquals(0, direction.y, 1.0e-4);
    }

    @Test
    void cameraAndVanillaAimReconstructExactlyOneViewFrame() {
        for (float pitch : new float[]{-170, -90, -20, 0, 80, 140, 270}) {
            Quaternionf frame = OrientationMath.turn(new Quaternionf().rotateZ(1.1f), 37, pitch);
            OrientationMath.Look look = OrientationMath.look(frame, 20);
            Quaternionf result = OrientationMath.cameraTilt(frame, look.yaw(), look.pitch())
                    .mul(OrientationMath.vanilla(look.yaw(), look.pitch()));
            sameFrame(frame, result);
            sameDirection(OrientationMath.forward(frame),
                    OrientationMath.forward(OrientationMath.vanilla(look.yaw(), look.pitch())));
        }
    }

    @Test
    void swimmingSpineFollowsGazeAndBodyFrontFollowsViewUp() {
        Quaternionf frame = OrientationMath.turn(new Quaternionf(), 50, 120);
        Quaternionf body = OrientationMath.swimmingBody(frame);
        sameDirection(OrientationMath.forward(frame), body.transform(new Vector3f(0, 1, 0)));
        sameDirection(frame.transform(new Vector3f(0, 1, 0)), body.transform(new Vector3f(0, 0, 1)));
    }

    @Test
    void headingDoesNotJumpThreeHundredSixtyDegrees() {
        OrientationMath.Look look = OrientationMath.look(OrientationMath.vanilla(-179, 0), 179);
        assertEquals(181, look.yaw(), 1.0e-3);
    }

    @Test
    void repeatedTurnsRemainNormalizedAndFinite() {
        Quaternionf frame = new Quaternionf();
        for (int i = 0; i < 10000; i++) {
            frame = OrientationMath.turn(frame, 0.7f, -0.3f);
        }
        assertTrue(Float.isFinite(frame.x) && Float.isFinite(frame.y)
                && Float.isFinite(frame.z) && Float.isFinite(frame.w));
        assertEquals(1, frame.lengthSquared(), 1.0e-5);
    }

    @Test
    void mouseTurnsGenerateRollWithoutARollInput() {
        Quaternionf frame = OrientationMath.turn(new Quaternionf(), 0, 80);
        frame = OrientationMath.turn(frame, 50, 0);
        OrientationMath.Look look = OrientationMath.look(frame, 0);
        assertTrue(Math.abs(OrientationMath.rollDegrees(frame, look.yaw(), look.pitch())) > 20);
    }

    @Test
    void invalidNetworkFramesAreRejected() {
        assertFalse(OrientationMath.valid(new Quaternionf(0, 0, 0, 0)));
        assertFalse(OrientationMath.valid(new Quaternionf(Float.NaN, 0, 0, 1)));
        assertFalse(OrientationMath.valid(new Quaternionf(Float.POSITIVE_INFINITY, 0, 0, 1)));
        assertFalse(OrientationMath.valid(new Quaternionf(0, 0, 0, 100)));
        assertTrue(OrientationMath.valid(OrientationMath.turn(new Quaternionf(), 50, 120)));
    }
}
