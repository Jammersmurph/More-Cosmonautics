package io.github.jammersmurph.morecosmonautics.brake;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BrakeRulesTest {
    @Test
    void strongestInputWinsAndMultipleBrakesDoNotAddStrength() {
        assertEquals(0, BrakeRules.signal(0, 0));
        assertEquals(7, BrakeRules.signal(7, 5));
        assertEquals(12, BrakeRules.signal(4, 12));
        assertEquals(8, BrakeRules.signal(8, 8));
        assertEquals(15, BrakeRules.signal(100, 1));
        assertEquals(0, BrakeRules.signal(-1, -7));
    }

    @Test
    void offDoesNothingAndFifteenStopsImmediately() {
        assertEquals(1, BrakeRules.retention(0, BrakeRules.TICK_SECONDS));
        assertEquals(0, BrakeRules.retention(15, BrakeRules.TICK_SECONDS));
        assertEquals(1, BrakeRules.settledRetention(1, 0.001)); // Unpowered must not snap small velocity.
        assertEquals(0, BrakeRules.settledRetention(0, 1e12));
    }

    @Test
    void oneThroughFourteenAreGradualMonotonicAndNeverReverseMotion() {
        double previous = 1;
        for (int power = 1; power <= 14; power++) {
            double retained = BrakeRules.retention(power, BrakeRules.TICK_SECONDS);
            assertTrue(retained > 0 && retained < previous);
            assertTrue(BrakeRules.settledRetention(retained, 100) > 0);
            previous = retained;
        }
    }

    @Test
    void dampingIsSubstepIndependentAndSettlesWithoutRestoringVelocity() {
        for (int power = 1; power <= 14; power++) {
            assertEquals(BrakeRules.retention(power, 1),
                    Math.pow(BrakeRules.retention(power, BrakeRules.TICK_SECONDS), 20), 1e-12);
            assertEquals(0, BrakeRules.settledRetention(BrakeRules.retention(power, 1), 0.005));
        }
        assertThrows(IllegalArgumentException.class, () -> BrakeRules.settledRetention(0.5, Double.NaN));
    }
}
