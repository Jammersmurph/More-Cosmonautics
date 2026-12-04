package io.github.jammersmurph.morecosmonautics.navigation;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HelmetWaypointProjectionTest {
    private final Matrix4f projection = new Matrix4f().perspective((float) Math.toRadians(70), 2, 0.05f, 10000);

    @Test
    void frontPlanetGetsAnOnScreenMarkerAndDistanceDoesNotAffectBearing() {
        var marker = HelmetWaypointProjection.project(0, 0, -1, new Quaternionf(), projection, 800, 400).orElseThrow();
        var distant = HelmetWaypointProjection.project(0, 0, -1e12, new Quaternionf(), projection, 800, 400).orElseThrow();
        assertFalse(marker.edge());
        assertEquals(400, marker.x(), 1e-6);
        assertEquals(200, marker.y(), 1e-6);
        assertEquals(marker, distant);
    }

    @Test
    void sideAndBehindTargetsStayAtTheCorrectEdgeRatherThanMirrorOntoTheCrosshair() {
        var right = HelmetWaypointProjection.project(10, 0, -1, new Quaternionf(), projection, 800, 400).orElseThrow();
        var rearRight = HelmetWaypointProjection.project(1, 0, 10, new Quaternionf(), projection, 800, 400).orElseThrow();
        var rear = HelmetWaypointProjection.project(0, 0, 1, new Quaternionf(), projection, 800, 400).orElseThrow();
        assertTrue(right.edge());
        assertTrue(rearRight.edge());
        assertEquals(782, right.x(), 1e-6);
        assertEquals(782, rearRight.x(), 1e-6);
        assertTrue(rear.edge());
        assertEquals(352, rear.y(), 1e-6);
    }

    @Test
    void actualCameraYawAndRollAreUsedWithoutAnotherCameraRotation() {
        var yaw = new Quaternionf().rotationY((float) Math.PI);
        var forward = HelmetWaypointProjection.project(0, 0, 1, yaw, projection, 800, 400).orElseThrow();
        assertFalse(forward.edge());
        assertEquals(400, forward.x(), 1e-3);
        var roll = new Quaternionf().rotationZ((float) (Math.PI / 2));
        var right = HelmetWaypointProjection.project(1, 0, -1, roll, projection, 800, 400).orElseThrow();
        assertTrue(right.y() > 200); // A rolled camera changes screen direction, not the world bearing.
    }

    @Test
    void invalidOrUnavailableProjectionDataHasNoFakeMarker() {
        assertTrue(HelmetWaypointProjection.project(0, 0, 0, new Quaternionf(), projection, 800, 400).isEmpty());
        assertTrue(HelmetWaypointProjection.project(Double.NaN, 0, -1, new Quaternionf(), projection, 800, 400).isEmpty());
        assertTrue(HelmetWaypointProjection.project(0, 0, -1, new Quaternionf(0, 0, 0, 0), projection, 800, 400).isEmpty());
        assertTrue(HelmetWaypointProjection.project(0, 0, -1, new Quaternionf(), projection, 20, 20).isEmpty());
    }

    @Test
    void renderedMatrixIncludesExtraViewRollWithoutDoubleApplyingTheCameraQuaternion() {
        var straight = HelmetWaypointProjection.project(0.2, 0, -1, projection, 800, 400).orElseThrow();
        var rendered = new Matrix4f(projection).mul(new Matrix4f().rotationZ((float) (Math.PI / 2)));
        var rolled = HelmetWaypointProjection.project(0.2, 0, -1, rendered, 800, 400).orElseThrow();
        assertTrue(straight.x() > 400);
        assertEquals(200, straight.y(), 1e-5);
        assertEquals(400, rolled.x(), 1e-4);
        assertTrue(rolled.y() < 200);
        assertFalse(rolled.edge());
    }

    @Test
    void directionProjectionIgnoresWorldTranslationButRespectsActualFieldOfView() {
        var a = HelmetWaypointProjection.project(0.2, 0.1, -1, projection, 800, 400).orElseThrow();
        var translated = new Matrix4f(projection).mul(new Matrix4f().translation(1000, -2000, 3000));
        var b = HelmetWaypointProjection.project(0.2, 0.1, -1, translated, 800, 400).orElseThrow();
        assertEquals(a.x(), b.x(), 1e-5);
        assertEquals(a.y(), b.y(), 1e-5);
        var zoomed = new Matrix4f().perspective((float) Math.toRadians(40), 2, 0.05f, 10000);
        var c = HelmetWaypointProjection.project(0.2, 0.1, -1, zoomed, 800, 400).orElseThrow();
        assertTrue(c.x() > a.x());
        assertTrue(c.y() < a.y());
    }
}
