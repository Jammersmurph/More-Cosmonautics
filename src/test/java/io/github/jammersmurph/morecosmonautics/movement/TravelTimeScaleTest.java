package io.github.jammersmurph.morecosmonautics.movement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TravelTimeScaleTest {
    @Test
    void appliesConfiguredCompressionToNativeDefaultInstances() {
        assertEquals(20, TravelTimeScale.defaultedTimescale(1, 20));
        assertEquals(1000, TravelTimeScale.defaultedTimescale(1, 1000));
    }

    @Test
    void preservesExplicitInstanceOverridesIncludingPauseAndReset() {
        assertEquals(1, TravelTimeScale.defaultedTimescale(1, 1));
        assertEquals(0, TravelTimeScale.defaultedTimescale(0, 20));
        assertEquals(-20, TravelTimeScale.defaultedTimescale(-20, 20));
        assertEquals(5, TravelTimeScale.defaultedTimescale(5, 20));
        assertEquals(200, TravelTimeScale.defaultedTimescale(200, 20));
    }

    @Test
    void clampsConfiguredValuesToTheSafeRange() {
        assertEquals(1, TravelTimeScale.clamp(Integer.MIN_VALUE));
        assertEquals(1, TravelTimeScale.clamp(0));
        assertEquals(20, TravelTimeScale.clamp(20));
        assertEquals(1000, TravelTimeScale.clamp(1001));
        assertEquals(1000, TravelTimeScale.defaultedTimescale(1, 1001));
    }
}
