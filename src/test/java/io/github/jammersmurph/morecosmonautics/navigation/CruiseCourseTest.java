package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CruiseCourseTest {
    @Test
    void coursesBelongToShipsAndUnchartedShipsDoNotInheritAnotherCrewsCourse() {
        assertEquals(new CruiseCourse.Consensus("", false), CruiseCourse.consensus(List.of(), false));
        assertEquals(new CruiseCourse.Consensus("", false), CruiseCourse.consensus(List.of("", ""), false));
        assertEquals(new CruiseCourse.Consensus("test:a", false),
                CruiseCourse.consensus(List.of("test:a", "test:a"), false));
        assertTrue(CruiseCourse.consensus(List.of("test:a", "test:b"), false).conflict());
        assertTrue(CruiseCourse.consensus(List.of("test:a", ""), false).conflict());
        assertTrue(CruiseCourse.consensus(List.of("test:a"), true).conflict());
        assertTrue(CruiseCourse.consensus(Arrays.asList("test:a", null), false).conflict());
        // Independent native instances do not share a static/global course.
        assertEquals("test:a", CruiseCourse.consensus(List.of("test:a"), false).target());
        assertEquals("test:b", CruiseCourse.consensus(List.of("test:b"), false).target());
    }

    @Test
    void gateUsesCruiseDirectionRatherThanCameraOrAMovingTargetEtaVeto() {
        Vector toTarget = new Vector(1000, 0, 0);
        assertTrue(CruiseCourse.onCourse(toTarget, new Vector(100, 0, 0)));
        assertFalse(CruiseCourse.onCourse(toTarget, new Vector(-100, 0, 0)));
        assertFalse(CruiseCourse.onCourse(toTarget, Vector.ZERO));
        assertFalse(CruiseCourse.onCourse(Vector.ZERO, new Vector(100, 0, 0)));
        assertFalse(CruiseCourse.onCourse(toTarget, new Vector(Double.NaN, 0, 0)));
    }

    @Test
    void boostSmoothlyRewardsTheFullThreeDimensionalAngle() {
        Vector target = direction(0);
        double previous = 2;
        for (double angle : new double[]{0, 15, 30, 45, 60, 89, 90, 120, 180}) {
            double expected = angle >= 90 ? 0 : Math.pow(Math.cos(Math.toRadians(angle)), 4);
            double weight = CruiseCourse.alignmentWeight(target, direction(angle));
            assertEquals(expected, weight, 1e-12);
            assertTrue(weight <= previous + 1e-12);
            assertEquals(weight, CruiseCourse.alignmentWeight(target, direction(-angle)), 1e-12);
            previous = weight;
        }
        assertEquals(0.25, CruiseCourse.alignmentWeight(target, direction(45)), 1e-12);
        assertEquals(45, CruiseCourse.alignmentDegrees(target, direction(45)), 1e-10);
        assertEquals(0, CruiseCourse.alignmentWeight(target, Vector.ZERO));
    }

    @Test
    void savedEarthFlightUsesTrueBearingNotFlattenedChartAngle() {
        Vector earth = new Vector(169056441.5411811, -324876509.9286326, -463578470.89654875);
        Vector cruise = new Vector(7.1284462613548385, -99.63020620014899, -4.7965890394243615);
        assertEquals(52.705871413417015, CruiseCourse.alignmentDegrees(earth, cruise), 1e-8);
        assertFalse(CruiseCourse.onCourse(earth, cruise));
        assertTrue(io.github.jammersmurph.morecosmonautics.movement.OffCourseBrake.offCourse(
                CruiseCourse.alignmentDegrees(earth, cruise)));
        Vector aligned = earth.multiply(500 / earth.length());
        assertEquals(0, CruiseCourse.alignmentDegrees(earth, aligned), 1e-5);
        assertEquals(1, CruiseCourse.alignmentWeight(earth, aligned), 1e-12);
        assertFalse(io.github.jammersmurph.morecosmonautics.movement.OffCourseBrake.offCourse(
                CruiseCourse.alignmentDegrees(earth, aligned)));
    }

    @Test
    void verticalMotionDoesNotDisappearOrReverseInTheControlPlane() {
        assertEquals(90, CruiseCourse.alignmentDegrees(new Vector(1, 0, 0), new Vector(0, 1, 0)), 1e-10);
        assertEquals(0, CruiseCourse.alignmentDegrees(new Vector(0, -1000, 0), new Vector(0, -100, 0)), 1e-10);
        assertEquals(180, CruiseCourse.alignmentDegrees(new Vector(0, -1000, 0), new Vector(0, 100, 0)), 1e-10);
        assertEquals(0.25, CruiseCourse.alignmentWeight(new Vector(1, 0, 0), new Vector(1, 1, 0)), 1e-12);
    }

    private static Vector direction(double degrees) {
        return new Vector(Math.cos(Math.toRadians(degrees)), Math.sin(Math.toRadians(degrees)), 0);
    }
}
