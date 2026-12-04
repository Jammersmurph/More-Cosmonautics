package io.github.jammersmurph.morecosmonautics.movement;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TravelTimeControlTest {
    @Test
    void launchAndPlanetaryFlightNeverAutomaticallyAccelerateOrbitalGravity() {
        var control = new TravelTimeControl();
        for (int tick = 0; tick < 2000; tick++) {
            assertEquals(1, control.effective(1, 20, false));
        }
    }

    @Test
    void onlyInterplanetaryCruiseAcceleratesAndEnteringPlanetFrameRestoresNativeTime() {
        var control = new TravelTimeControl();
        assertEquals(1, control.effective(1, 20, false)); // ascent
        assertEquals(20, control.effective(1, 20, true)); // cleared planet influence
        assertEquals(20, control.effective(20, 20, true));
        assertEquals(1, control.effective(20, 20, false)); // approach another planet
        assertEquals(1, control.effective(1, 20, false)); // reentry
        assertEquals(20, control.effective(1, 20, true)); // next cruise
    }

    @Test
    void liveConfigDisableRestoresAnAddonOwnedBoost() {
        var control = new TravelTimeControl();
        assertEquals(20, control.effective(1, 20, true));
        assertEquals(1, control.effective(20, 1, true));
        assertEquals(50, control.effective(1, 50, true));
    }

    @Test
    void nativeCommandsArePreservedEvenWhenTheySetTheSameValueOrResetToOne() {
        for (int requested : new int[]{-20, 0, 1, 20, 100}) {
            var control = new TravelTimeControl();
            assertEquals(20, control.effective(1, 20, true));
            control.externalChange();
            assertTrue(control.isOverridden());
            assertEquals(requested, control.effective(requested, 50, false));
            assertEquals(requested, control.effective(requested, 50, true));
        }
        var nearPlanet = new TravelTimeControl();
        assertEquals(1, nearPlanet.effective(1, 20, false));
        nearPlanet.externalChange(); // /rn reset while already at 1
        assertEquals(1, nearPlanet.effective(1, 20, true));
    }

    @Test
    void ourSetterDoesNotLookLikeAUserOverride() {
        var control = new TravelTimeControl();
        assertEquals(20, control.effective(1, 20, true));
        control.beginInternalChange();
        try {
            control.externalChange(); // the setTimescale mixin sees our call
        } finally {
            control.endInternalChange();
        }
        assertEquals(1, control.effective(20, 20, false));
    }

    @Test
    void existingAndUnexpectedNonDefaultTimescalesAreNeverClaimed() {
        var existing = new TravelTimeControl();
        assertEquals(8, existing.effective(8, 20, false));
        assertEquals(8, existing.effective(8, 20, true));
        var changed = new TravelTimeControl();
        assertEquals(20, changed.effective(1, 20, true));
        assertEquals(6, changed.effective(6, 20, false));
        assertEquals(6, changed.effective(6, 20, true));
    }
}
