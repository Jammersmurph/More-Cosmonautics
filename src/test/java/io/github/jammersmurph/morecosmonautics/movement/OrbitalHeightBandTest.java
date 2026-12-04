package io.github.jammersmurph.morecosmonautics.movement;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrbitalHeightBandTest {
    private final OrbitalHeightBand band = new OrbitalHeightBand(-100, 100);

    @Test
    void bothBoundariesClipTravelAndStopOnlyOutwardMomentum() {
        assertEquals(100, band.constrain(90, 10000));
        assertEquals(-100, band.constrain(-90, -10000));
        assertEquals(25, band.constrain(0, 25));
        assertEquals(0, band.velocity(100, 500));
        assertEquals(0, band.velocity(-100, -500));
        assertEquals(-500, band.velocity(100, -500));
        assertEquals(500, band.velocity(-100, 500));
        assertEquals(500, band.velocity(99, 500));
    }

    @Test
    void legacyOutOfBandShipsAreNotTeleportedAndCanReturnInward() {
        assertEquals(1000, band.constrain(1000, 2000));
        assertEquals(900, band.constrain(1000, 900));
        assertEquals(0, band.constrain(1000, 0));
        assertEquals(-100, band.constrain(1000, -2000));
        assertEquals(-1000, band.constrain(-1000, -2000));
        assertEquals(-900, band.constrain(-1000, -900));
        assertEquals(0, band.velocity(1000, 5));
        assertEquals(-5, band.velocity(1000, -5));
    }

    @Test
    void liveCustomPlanetClearanceWidensTheBandInBothDirections() {
        var expanded = band.include(1000, 200).include(-2000, 400);
        assertEquals(-2400, expanded.lower());
        assertEquals(1200, expanded.upper());
        assertThrows(IllegalArgumentException.class, () -> band.include(Double.NaN, 200));
        assertThrows(IllegalArgumentException.class, () -> new OrbitalHeightBand(100, -100));
    }
}
