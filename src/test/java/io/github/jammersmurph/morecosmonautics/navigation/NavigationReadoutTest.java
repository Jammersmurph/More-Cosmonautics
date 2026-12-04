package io.github.jammersmurph.morecosmonautics.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NavigationReadoutTest {
    @Test
    void separatesOrbitalSpeedFromClosingSpeedAndDoesNotUseFacing() {
        var approaching = NavigationReadout.measure(10000, 0, 0, 50, 0, 0, 0, 0, 0, 1).orElseThrow();
        assertEquals(50, approaching.closingMetersPerSecond());
        assertEquals(50, approaching.speedMetersPerSecond());
        var sideways = NavigationReadout.measure(10000, 0, 0, 0, 50, 0, 0, 0, 0, 1).orElseThrow();
        assertEquals(50, sideways.speedMetersPerSecond());
        assertEquals(0, sideways.closingMetersPerSecond());
        var away = NavigationReadout.measure(10000, 0, 0, -50, 0, 0, 0, 0, 0, 1).orElseThrow();
        assertEquals(-50, away.closingMetersPerSecond());
    }

    @Test
    void subtractsPlanetMotionBeforeCalculatingApproach() {
        var movingPlanet = NavigationReadout.measure(10000, 0, 0, 50, 0, 0, 60, 0, 0, 1).orElseThrow();
        assertEquals(-10, movingPlanet.closingMetersPerSecond());
        var sameVelocity = NavigationReadout.measure(10000, 0, 0, 50, 0, 0, 50, 0, 0, 1).orElseThrow();
        assertEquals(0, sameVelocity.closingMetersPerSecond());
    }

    @Test
    void scalesSimulatedMotionByActualClockNotConfiguredMaximum() {
        var nativeClock = NavigationReadout.measure(10000, 0, 0, 50, 0, 0, 0, 0, 0, 1).orElseThrow();
        var compressed = NavigationReadout.measure(10000, 0, 0, 50, 0, 0, 0, 0, 0, 20).orElseThrow();
        assertEquals(50, nativeClock.closingMetersPerSecond());
        assertEquals(1000, compressed.closingMetersPerSecond());
        assertEquals(1000, compressed.speedMetersPerSecond());
        assertEquals(nativeClock.distanceMeters(), compressed.distanceMeters());
        var paused = NavigationReadout.measure(10000, 0, 0, 50, 0, 0, 0, 0, 0, 0).orElseThrow();
        assertEquals(0, paused.closingMetersPerSecond());
        var reverse = NavigationReadout.measure(10000, 0, 0, 50, 0, 0, 0, 0, 0, -2).orElseThrow();
        assertEquals(-100, reverse.closingMetersPerSecond());
        assertEquals(100, reverse.speedMetersPerSecond());
    }

    @Test
    void invalidSamplesAreUnavailableNotInventedZeroSpeeds() {
        assertTrue(NavigationReadout.measure(0, 0, 0, 1, 0, 0, 0, 0, 0, 1).isEmpty());
        assertTrue(NavigationReadout.measure(Double.NaN, 0, 0, 1, 0, 0, 0, 0, 0, 1).isEmpty());
        assertTrue(NavigationReadout.measure(100, 0, 0, Double.POSITIVE_INFINITY, 0, 0, 0, 0, 0, 1).isEmpty());
        assertTrue(NavigationReadout.measure(100, 0, 0, 1, 0, 0, Double.NaN, 0, 0, 1).isEmpty());
    }

    @Test
    void formatsAstronomicalDistancesAndSignedSpeedsWithExplicitUnits() {
        assertEquals("2.00 million km", NavigationReadout.distance(2e9));
        assertEquals("30.0 km", NavigationReadout.distance(30000));
        assertEquals("50.0 m", NavigationReadout.distance(50));
        assertEquals("2.00 km/s", NavigationReadout.speed(2000));
        assertEquals("-30.0 m/s", NavigationReadout.speed(-30));
    }

    @Test
    void etaUsesClosingSpeedAndNeverPromisesArrivalWhenRecedingOrStationary() {
        assertEquals(200, NavigationReadout.etaSeconds(10_000, 50).orElseThrow());
        assertTrue(NavigationReadout.etaSeconds(10_000, -50).isEmpty());
        assertTrue(NavigationReadout.etaSeconds(10_000, 0).isEmpty());
        assertTrue(NavigationReadout.etaSeconds(Double.NaN, 50).isEmpty());
        assertTrue(NavigationReadout.etaSeconds(10_000, Double.POSITIVE_INFINITY).isEmpty());
        assertEquals(0, NavigationReadout.etaSeconds(0, 50).orElseThrow());
        assertEquals("<1 s", NavigationReadout.duration(0.1));
        assertEquals("30 s", NavigationReadout.duration(30));
        assertEquals("2.0 min", NavigationReadout.duration(120));
        assertEquals("2.0 h", NavigationReadout.duration(7200));
        assertEquals("2.0 d", NavigationReadout.duration(172800));
    }
}
