package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.navigation.NavigationMath.Vector;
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
    void guidanceUsesCruiseDirectionAndRejectsUndefinedBearings() {
        Vector toTarget = new Vector(1000, 0, 0);
        assertEquals(0, CruiseCourse.alignmentDegrees(toTarget, new Vector(100, 0, 0)));
        assertEquals(180, CruiseCourse.alignmentDegrees(toTarget, new Vector(-100, 0, 0)));
        assertTrue(Double.isNaN(CruiseCourse.alignmentDegrees(toTarget, Vector.ZERO)));
        assertTrue(Double.isNaN(CruiseCourse.alignmentDegrees(Vector.ZERO, new Vector(100, 0, 0))));
        assertTrue(Double.isNaN(CruiseCourse.alignmentDegrees(toTarget, new Vector(Double.NaN, 0, 0))));
    }

    @Test
    void guidanceMeasuresTheFullThreeDimensionalAngle() {
        Vector target = direction(0);
        for (double angle : new double[]{0, 15, 30, 45, 60, 89, 90, 120, 180}) {
            assertEquals(angle, CruiseCourse.alignmentDegrees(target, direction(angle)), 1e-10);
            assertEquals(angle, CruiseCourse.alignmentDegrees(target, direction(-angle)), 1e-10);
        }
        assertEquals(45, CruiseCourse.alignmentDegrees(target, direction(45)), 1e-10);
    }

    @Test
    void savedEarthFlightUsesTrueBearingNotFlattenedChartAngle() {
        Vector earth = new Vector(169056441.5411811, -324876509.9286326, -463578470.89654875);
        Vector cruise = new Vector(7.1284462613548385, -99.63020620014899, -4.7965890394243615);
        assertEquals(52.705871413417015, CruiseCourse.alignmentDegrees(earth, cruise), 1e-8);
        Vector aligned = earth.multiply(500 / earth.length());
        assertEquals(0, CruiseCourse.alignmentDegrees(earth, aligned), 1e-5);
    }

    @Test
    void verticalMotionDoesNotDisappearOrReverseInTheControlPlane() {
        assertEquals(90, CruiseCourse.alignmentDegrees(new Vector(1, 0, 0), new Vector(0, 1, 0)), 1e-10);
        assertEquals(0, CruiseCourse.alignmentDegrees(new Vector(0, -1000, 0), new Vector(0, -100, 0)), 1e-10);
        assertEquals(180, CruiseCourse.alignmentDegrees(new Vector(0, -1000, 0), new Vector(0, 100, 0)), 1e-10);
        assertEquals(45, CruiseCourse.alignmentDegrees(new Vector(1, 0, 0), new Vector(1, 1, 0)), 1e-10);
    }

    private static Vector direction(double degrees) {
        return new Vector(Math.cos(Math.toRadians(degrees)), Math.sin(Math.toRadians(degrees)), 0);
    }
}
