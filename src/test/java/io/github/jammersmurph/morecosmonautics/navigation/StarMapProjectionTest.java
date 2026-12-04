package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StarMapProjectionTest {
    @Test
    void focusProjectsToCenterAndSystemTranslationDoesNotChangeTheMap() {
        var center = new StarMapBody.Point(4e9, 1e8, -3e9);
        var point = new StarMapBody.Point(4.1e9, 1e8, -3.2e9);
        var projected = StarMapProjection.project(point, center, 1e-6, 200, 100);
        var shifted = StarMapProjection.project(new StarMapBody.Point(1e8, 0, -2e8),
                new StarMapBody.Point(0, 0, 0), 1e-6, 200, 100);
        assertEquals(shifted.x(), projected.x(), 1e-10);
        assertEquals(shifted.y(), projected.y(), 1e-10);
        assertEquals(new StarMapProjection.ScreenPoint(200, 100),
                StarMapProjection.project(center, center, 1, 200, 100));
    }

    @Test
    void projectionIsAngledNotAFlatCircularMapAndHitTestingMatchesDrawnCoordinates() {
        var origin = new StarMapBody.Point(0, 0, 0);
        var point = StarMapProjection.project(new StarMapBody.Point(100, 0, 0), origin, 1, 0, 0);
        assertNotEquals(0, point.y());
        assertTrue(StarMapProjection.hit(point, point.x() + 3, point.y() + 4, 5));
        assertFalse(StarMapProjection.hit(point, point.x() + 10, point.y(), 5));
        assertEquals(0.25, StarMapProjection.clampZoom(0.001));
        assertEquals(32, StarMapProjection.clampZoom(1000));
        assertEquals(1, StarMapProjection.clampZoom(Double.NaN));
    }

    @Test
    void clipsAnOffScreenCourseBeforeAnyPixelLoopRuns() {
        var a = new StarMapProjection.ScreenPoint(-1e9, 50);
        var b = new StarMapProjection.ScreenPoint(1e9, 50);
        var line = StarMapProjection.clip(a, b, 10, 10, 90, 90).orElseThrow();
        assertEquals(10, line.start().x(), 1e-6);
        assertEquals(90, line.end().x(), 1e-6);
        assertEquals(50, line.start().y(), 1e-6);
        assertTrue(StarMapProjection.clip(new StarMapProjection.ScreenPoint(-100, -100),
                new StarMapProjection.ScreenPoint(-50, -50), 0, 0, 100, 100).isEmpty());
        assertTrue(StarMapProjection.clip(new StarMapProjection.ScreenPoint(Double.NaN, 1),
                b, 0, 0, 100, 100).isEmpty());
        var extreme = StarMapProjection.clip(new StarMapProjection.ScreenPoint(-1e200, 50),
                new StarMapProjection.ScreenPoint(1e200, 50), 10, 10, 90, 90).orElseThrow();
        assertTrue(extreme.start().x() >= 10 && extreme.start().x() <= 90);
        assertTrue(extreme.end().x() >= 10 && extreme.end().x() <= 90);
    }

    @Test
    void snapshotOrbitPointsAreDefensiveAndNeverAlterUniverseCoordinates() {
        var points = new ArrayList<StarMapBody.Point>();
        points.add(new StarMapBody.Point(1, 2, 3));
        var body = new StarMapBody("Moon", "Earth", null, false, points.getFirst(), points);
        points.clear();
        assertEquals(1, body.orbit().size());
        assertThrows(UnsupportedOperationException.class, () -> body.orbit().clear());
        assertEquals(new StarMapBody.Point(1, 2, 3), body.position());
        assertFalse(new StarMapBody.Point(Double.POSITIVE_INFINITY, 0, 0).finite());
    }

    @Test
    void shipArrowUsesProjectedVelocityNotCameraOrBearingToDestination() {
        var velocity = new StarMapBody.Point(100, 0, 20);
        double angle = StarMapProjection.motionAngle(velocity).orElseThrow();
        var projected = StarMapProjection.project(velocity, new StarMapBody.Point(0, 0, 0), 1, 0, 0);
        double length = Math.hypot(projected.x(), projected.y());
        // An upward icon rotated by this angle points along the same projection as the orbit's motion.
        assertEquals(projected.x() / length, Math.sin(angle), 1e-12);
        assertEquals(projected.y() / length, -Math.cos(angle), 1e-12);
        double reverse = StarMapProjection.motionAngle(new StarMapBody.Point(-100, 0, -20)).orElseThrow();
        assertEquals(-Math.sin(angle), Math.sin(reverse), 1e-12);
        assertEquals(-Math.cos(angle), Math.cos(reverse), 1e-12);
        assertTrue(StarMapProjection.motionAngle(new StarMapBody.Point(0, 0, 0)).isEmpty());
        assertTrue(StarMapProjection.motionAngle(null).isEmpty());
        assertTrue(StarMapProjection.motionAngle(new StarMapBody.Point(Double.NaN, 0, 0)).isEmpty());
    }

    @Test
    void cursorZoomKeepsTheSameAngledMapPointUnderTheMouseAfterPanning() {
        var focus = new StarMapBody.Point(4e9, 1e8, -3e9);
        var body = new StarMapBody.Point(4.1e9, 1.2e8, -3.2e9);
        var center = new StarMapProjection.ScreenPoint(283, -145);
        double oldZoom = 2, baseScale = 1e-6;
        var cursor = StarMapProjection.project(body, focus, baseScale * oldZoom, center.x(), center.y());
        for (double newZoom : new double[]{0.25, 1, 2.36, 32}) {
            var moved = StarMapProjection.zoomAt(center, cursor.x(), cursor.y(), oldZoom, newZoom);
            var projected = StarMapProjection.project(body, focus, baseScale * newZoom, moved.x(), moved.y());
            assertEquals(cursor.x(), projected.x(), 1e-9);
            assertEquals(cursor.y(), projected.y(), 1e-9);
            var restored = StarMapProjection.zoomAt(moved, cursor.x(), cursor.y(), newZoom, oldZoom);
            assertEquals(center.x(), restored.x(), 1e-9);
            assertEquals(center.y(), restored.y(), 1e-9);
        }
    }

    @Test
    void cursorZoomDoesNotDriftAtLimitsOrWhenScrollingOverTheMapCentre() {
        var center = new StarMapProjection.ScreenPoint(200, 100);
        assertEquals(center, StarMapProjection.zoomAt(center, 200, 100, 1, 32));
        assertEquals(center, StarMapProjection.zoomAt(center, 15, 30, 32, 100));
        assertEquals(center, StarMapProjection.zoomAt(center, 15, 30, 0.25, 0.01));
        assertEquals(center, StarMapProjection.zoomAt(center, Double.NaN, 30, 1, 2));
    }
}
