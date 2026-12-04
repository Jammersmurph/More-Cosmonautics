package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CruiseMetricTest {
    @Test
    void targetApproachSmoothlyDecompressesWithoutExpandingItsProtectedEnvelope() {
        assertEquals(1, CruiseMetric.approachWeight(100_000));
        assertEquals(1, CruiseMetric.approachWeight(1_000_000));
        assertEquals(0.5, CruiseMetric.approachWeight(50_000), 1e-12);
        assertEquals(0, CruiseMetric.approachWeight(0));
        assertEquals(0, CruiseMetric.approachWeight(-1));
        assertEquals(0, CruiseMetric.approachWeight(Double.NaN));
        double previous = 0;
        for (int gap = 0; gap <= 100_000; gap += 1000) {
            double weight = CruiseMetric.approachWeight(gap);
            assertTrue(weight >= previous && weight <= 1);
            previous = weight;
        }
    }

    @Test
    void mapsEmptyTravelWithoutMultiplyingInheritedPlanetaryVelocity() {
        var planet = new Vector(25000, 0, 0);
        var ship = new Vector(25100, 0, 0);
        var extra = CruiseMetric.extra(ship, planet, 0.05, 1000);
        assertEquals(4995, extra.x(), 1e-9);
        assertEquals(5000, extra.x() + 100 * 0.05, 1e-9);
        assertEquals(Vector.ZERO, CruiseMetric.extra(planet, planet, 0.05, 1000));
        assertEquals(Vector.ZERO, CruiseMetric.extra(ship, planet, 0.05, 1));
        assertEquals(new Vector(25100, 0, 0), ship); // Physical input unchanged.
    }

    @Test
    void preservesPhysicalReverseBrakingDirectionAndNormalTimeSteps() {
        var planet = new Vector(10, 20, 30);
        var forward = CruiseMetric.extra(new Vector(110, 20, 30), planet, 0.05, 1000);
        var slower = CruiseMetric.extra(new Vector(60, 20, 30), planet, 0.05, 1000);
        var reverse = CruiseMetric.extra(new Vector(-90, 20, 30), planet, 0.05, 1000);
        assertEquals(forward.x() / 2, slower.x(), 1e-9);
        assertEquals(-forward.x(), reverse.x(), 1e-9);
        assertEquals(Vector.ZERO, CruiseMetric.extra(planet, planet, 1, 1000));
        assertEquals(Vector.ZERO, CruiseMetric.extra(planet, Vector.ZERO, -1, 1000));
    }

    @Test
    void detectsPlanetCrossingEvenWhenBothEndpointsAreOutside() {
        var start = new Vector(-100, 0, 0);
        var delta = new Vector(200, 0, 0);
        for (double entry : new double[]{CruiseMetric.sphereEntry(start, delta, 10),
                CruiseMetric.boxEntry(start, delta, 10)}) {
            assertEquals(0.45, entry, 1e-12);
            Vector stopped = start.add(CruiseMetric.clip(delta, entry));
            assertTrue(stopped.x() < -10);
            assertTrue(stopped.x() >= -12);
        }
    }

    @Test
    void nearBodyRegionsRemainNativeAndMovingAwayDoesNotHitADistantPlanet() {
        assertEquals(0, CruiseMetric.sphereEntry(new Vector(0, 0, 0), new Vector(1000, 0, 0), 100));
        assertEquals(0, CruiseMetric.boxEntry(new Vector(99, 99, 99), new Vector(1000, 0, 0), 100));
        assertEquals(1, CruiseMetric.sphereEntry(new Vector(101, 0, 0), new Vector(1000, 0, 0), 100));
        assertEquals(1, CruiseMetric.boxEntry(new Vector(101, 0, 0), new Vector(1000, 0, 0), 100));
        assertEquals(1, CruiseMetric.sphereEntry(new Vector(-100, 20, 0), new Vector(200, 0, 0), 10));
        assertEquals(0.5, CruiseMetric.sphereEntry(new Vector(-100, 10, 0), new Vector(200, 0, 0), 10), 1e-12);
    }

    @Test
    void protectsCubeCornersWithoutShrinkingTheBodyOrItsNativeShell() {
        double radius = 3_600_000, guard = radius + 20_000 + PlanetGravityRange.EXTRA_RANGE;
        assertEquals(0, CruiseMetric.boxEntry(new Vector(radius, radius, radius),
                new Vector(100000, 0, 0), guard));
        var start = new Vector(-10_000_000, radius, radius);
        var delta = new Vector(30_000_000, 0, 0);
        var stopped = start.add(CruiseMetric.clip(delta, CruiseMetric.boxEntry(start, delta, guard)));
        assertTrue(stopped.x() < -guard);
        assertEquals(radius, stopped.y());
        assertEquals(radius, stopped.z());
    }

    @Test
    void usesTheEarliestOfMultipleObstaclesAndRejectsBadNumerics() {
        var delta = new Vector(10000, 0, 0);
        double near = CruiseMetric.sphereEntry(new Vector(-1000, 0, 0), delta, 100);
        double far = CruiseMetric.sphereEntry(new Vector(-5000, 0, 0), delta, 100);
        assertTrue(near < far);
        assertTrue(CruiseMetric.clip(delta, Math.min(near, far)).x() < 900);
        assertEquals(0, CruiseMetric.boxEntry(new Vector(Double.NaN, 0, 0), delta, 10));
        assertEquals(Vector.ZERO, CruiseMetric.extra(new Vector(Double.NaN, 0, 0), Vector.ZERO, 1, 1000));
        assertEquals(1, CruiseMetric.clamp(0));
        assertEquals(1000, CruiseMetric.clamp(1000000));
    }
}
