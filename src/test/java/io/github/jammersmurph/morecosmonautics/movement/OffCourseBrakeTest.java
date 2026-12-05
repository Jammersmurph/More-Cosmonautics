package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OffCourseBrakeTest {
    @Test
    void onlyExcessPhysicalCruiseSpeedIsRemovedWithoutSteering() {
        Vector velocity = new Vector(-300, 400, 0);
        Vector limited = OffCourseBrake.limit(velocity, 100);
        assertEquals(new Vector(-60, 80, 0), limited);
        assertEquals(100, limited.length(), 1e-9);
        assertSame(velocity, OffCourseBrake.limit(velocity, 0));
        assertSame(velocity, OffCourseBrake.limit(velocity, 1000));
        assertFalse(OffCourseBrake.offCourse(15));
        assertTrue(OffCourseBrake.offCourse(15.1));
        assertTrue(OffCourseBrake.offCourse(180));
        assertFalse(OffCourseBrake.offCourse(Double.NaN));
    }

    @Test
    void boostFadesContinuouslyAcrossTenToFifteenDegrees() {
        assertEquals(1, OffCourseBrake.boostWeight(0));
        assertEquals(1, OffCourseBrake.boostWeight(10));
        assertEquals(0.5, OffCourseBrake.boostWeight(12.5), 1e-12);
        assertEquals(0, OffCourseBrake.boostWeight(15));
        assertEquals(0, OffCourseBrake.boostWeight(44.32885897640113));
        assertEquals(0, OffCourseBrake.boostWeight(90));
        double previous = 1;
        for (double angle = 10; angle < 15; angle += 0.05) {
            double weight = OffCourseBrake.boostWeight(angle);
            assertTrue(weight <= previous + 1e-12 && weight >= 0);
            previous = weight;
        }
    }
}
