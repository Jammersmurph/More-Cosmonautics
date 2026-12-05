package io.github.jammersmurph.morecosmonautics.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RouteGeometryTest {
    @Test
    void anotherPlanetOnSurfaceUsesUpwardDepartureCueOnly() {
        var guide = RouteGeometry.forCourse(false, true, -1e9, -2e9, 3e9, 1000, 2).orElseThrow();
        assertEquals(0, guide.x());
        assertEquals(1.88, guide.y(), 1e-12);
        assertEquals(0, guide.z());
        assertTrue(guide.offChart());
    }

    @Test
    void deepSpaceAndSamePlanetKeepTheirActualBearing() {
        var actual = RouteGeometry.project(-2000, -1000, 3000, 10000, 2);
        assertEquals(actual, RouteGeometry.forCourse(true, true, -2000, -1000, 3000, 10000, 2));
        assertEquals(actual, RouteGeometry.forCourse(false, false, -2000, -1000, 3000, 10000, 2));
        assertTrue(RouteGeometry.forCourse(false, true, 1, 2, 3, 0, 2).isEmpty());
    }

    @Test
    void insideChartEndpointUsesNativeScaleAndSignedThreeDimensionalBearing() {
        var guide = RouteGeometry.project(-2000, 1000, 3000, 10000, 2).orElseThrow();
        assertEquals(-0.2, guide.x(), 1e-12);
        assertEquals(0.1, guide.y(), 1e-12);
        assertEquals(0.3, guide.z(), 1e-12);
        assertFalse(guide.offChart());
    }

    @Test
    void farDestinationStaysWithinChartWithoutChangingItsBearing() {
        var guide = RouteGeometry.project(-3e12, 4e12, 0, 1e6, 2).orElseThrow();
        assertTrue(guide.offChart());
        assertEquals(1.88, Math.hypot(guide.x(), guide.y()), 1e-12);
        assertEquals(-0.75, guide.x() / guide.y(), 1e-12);
    }

    @Test
    void zoomingOutCanRevealExactDestinationWithoutChangingUniverseCoordinates() {
        assertTrue(RouteGeometry.project(1000, 0, 0, 10, 2).orElseThrow().offChart());
        var zoomed = RouteGeometry.project(1000, 0, 0, 1000, 2).orElseThrow();
        assertFalse(zoomed.offChart());
        assertEquals(1, zoomed.x(), 1e-12);
    }

    @Test
    void degenerateAndNonFiniteInputsNeverProduceBadVertices() {
        assertTrue(RouteGeometry.project(0, 0, 0, 1, 2).isEmpty());
        for (double invalid : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertTrue(RouteGeometry.project(1, 2, 3, invalid, 2).isEmpty());
            assertTrue(RouteGeometry.project(1, 2, 3, 1, invalid).isEmpty());
        }
        assertTrue(RouteGeometry.project(Double.NaN, 1, 1, 1, 2).isEmpty());
        assertTrue(RouteGeometry.project(1, Double.POSITIVE_INFINITY, 1, 1, 2).isEmpty());
        var huge = RouteGeometry.project(1e300, 1e300, 1e300, 1, 2).orElseThrow();
        assertTrue(Double.isFinite(huge.x()));
        assertEquals(1.88, Math.hypot(Math.hypot(huge.x(), huge.y()), huge.z()), 1e-12);
    }
}
