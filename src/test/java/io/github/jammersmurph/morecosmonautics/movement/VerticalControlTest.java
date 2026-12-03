package io.github.jammersmurph.morecosmonautics.movement;

import org.junit.jupiter.api.Test;

import static io.github.jammersmurph.morecosmonautics.movement.VerticalControl.*;
import static org.junit.jupiter.api.Assertions.*;

class VerticalControlTest {
    @Test
    void jumpIsUpAndShiftIsDown() {
        assertEquals(1, input(true, false));
        assertEquals(-1, input(false, true));
    }

    @Test
    void bothOrNeitherCancelVerticalInput() {
        assertEquals(0, input(true, true));
        assertEquals(0, input(false, false));
    }

    @Test
    void nudgeAddsOnlyTheHeldDirection() {
        assertEquals(0.1 + NUDGE, verticalSpeed(0.1, 1), 1.0e-12);
        assertEquals(0.1 - NUDGE, verticalSpeed(0.1, -1), 1.0e-12);
    }

    @Test
    void noInputPreservesExistingDriftWithoutACap() {
        assertEquals(2.5, verticalSpeed(2.5, 0), 1.0e-12);
        assertEquals(2.5 + NUDGE, verticalSpeed(2.5, 1), 1.0e-12);
    }
}
