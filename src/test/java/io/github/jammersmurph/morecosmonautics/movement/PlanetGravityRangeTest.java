package io.github.jammersmurph.morecosmonautics.movement;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlanetGravityRangeTest {
    private static final double RADIUS = 3_600_000;
    private static final double TRANSFER = 20_000;

    @Test
    void capsVesperAtTenThousandMetresBeyondNativeReentryNotNinetyThousandKilometres() {
        assertEquals(10_000, PlanetGravityRange.EXTRA_RANGE);
        assertTrue(PlanetGravityRange.contains(RADIUS + TRANSFER + 10_000, 0, 0, RADIUS, TRANSFER, true));
        assertFalse(PlanetGravityRange.contains(RADIUS + TRANSFER + 10_001, 0, 0, RADIUS, TRANSFER, true));
        assertFalse(PlanetGravityRange.contains(95_000_000, 0, 0, RADIUS, TRANSFER, true));
    }

    @Test
    void retainsAllOfTheNativeAtmosphereAndOneThousandMetreLaunchOffset() {
        for (boolean sphere : new boolean[]{false, true}) {
            assertTrue(PlanetGravityRange.contains(0, 0, 0, RADIUS, TRANSFER, sphere));
            assertTrue(PlanetGravityRange.contains(0, RADIUS, 0, RADIUS, TRANSFER, sphere));
            assertTrue(PlanetGravityRange.contains(0, RADIUS + TRANSFER, 0, RADIUS, TRANSFER, sphere));
            assertTrue(PlanetGravityRange.contains(0, RADIUS + TRANSFER + 1000, 0, RADIUS, TRANSFER, sphere));
        }
    }

    @Test
    void cubeCornersAndEdgesAreNotMistakenForAlreadyBeingOutsideThePlanet() {
        assertTrue(PlanetGravityRange.contains(RADIUS, RADIUS, RADIUS, RADIUS, TRANSFER, false));
        assertTrue(PlanetGravityRange.contains(RADIUS + 20_000, RADIUS + 20_000, 0, RADIUS, TRANSFER, false));
        assertFalse(PlanetGravityRange.contains(RADIUS + 22_000, RADIUS + 22_000, 0, RADIUS, TRANSFER, false));
        assertTrue(PlanetGravityRange.contains(RADIUS + 17_000, RADIUS + 17_000, RADIUS + 17_000,
                RADIUS, TRANSFER, false));
        assertFalse(PlanetGravityRange.contains(RADIUS + 18_000, RADIUS + 18_000, RADIUS + 18_000,
                RADIUS, TRANSFER, false));
    }

    @Test
    void capsApplyToEveryRadiusAndEachDatapacksOwnTransitionHeight() {
        for (double radius : new double[]{10_000, 750_000, RADIUS, 6_000_000}) {
            for (double transfer : new double[]{0, 1000, TRANSFER, 50_000}) {
                assertTrue(PlanetGravityRange.contains(-radius - transfer - 9999, 0, 0, radius, transfer, false));
                assertFalse(PlanetGravityRange.contains(-radius - transfer - 10_001, 0, 0, radius, transfer, false));
            }
        }
    }

    @Test
    void malformedGeometryTriggersIntegrationFallbackRatherThanInventingNoGravity() {
        assertThrows(IllegalArgumentException.class,
                () -> PlanetGravityRange.contains(Double.NaN, 0, 0, RADIUS, TRANSFER, true));
        assertThrows(IllegalArgumentException.class,
                () -> PlanetGravityRange.contains(0, 0, 0, 0, TRANSFER, true));
        assertThrows(IllegalArgumentException.class,
                () -> PlanetGravityRange.contains(0, 0, 0, RADIUS, -1, true));
    }
}
