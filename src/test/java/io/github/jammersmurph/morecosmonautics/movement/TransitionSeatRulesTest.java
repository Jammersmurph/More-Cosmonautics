package io.github.jammersmurph.morecosmonautics.movement;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TransitionSeatRulesTest {
    @Test
    void missingOrDifferentShipOwnershipNeverAddsAnotherShipsSeat() {
        var ship = java.util.UUID.randomUUID();
        assertTrue(TransitionSeatRules.matchingHost(ship, ship));
        assertFalse(TransitionSeatRules.matchingHost(ship, java.util.UUID.randomUUID()));
        assertFalse(TransitionSeatRules.matchingHost(ship, null));
        assertFalse(TransitionSeatRules.matchingHost(null, null));
    }
    @Test
    void waitingForOriginalSeatIsBoundedAndRequiresTheAcceptedDestination() {
        assertTrue(TransitionSeatRules.retry(0, true, true, false, false, 0));
        assertTrue(TransitionSeatRules.retry(100, true, true, false, false, 5));
        assertFalse(TransitionSeatRules.retry(101, true, true, false, false, 0));
        assertFalse(TransitionSeatRules.retry(0, false, true, false, false, 0));
        assertFalse(TransitionSeatRules.retry(0, true, false, false, false, 0));
    }

    @Test
    void neverReboardsAfterIntentionalDepartureOrAnotherVehicle() {
        assertFalse(TransitionSeatRules.retry(2, true, true, true, false, 0));
        assertFalse(TransitionSeatRules.retry(2, true, true, false, true, 0));
        assertFalse(TransitionSeatRules.retry(2, true, true, false, false, 17));
        assertFalse(TransitionSeatRules.retry(2, true, true, false, false, Double.NaN));
    }

    @Test
    void passengerResyncIsFiniteAndNotAPacketEveryTick() {
        int packets = 0;
        for (int age = 0; age <= 1000; age++) if (TransitionSeatRules.resync(age)) packets++;
        assertEquals(5, packets);
        assertFalse(TransitionSeatRules.resync(1001));
    }
}
