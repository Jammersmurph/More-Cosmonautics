package io.github.jammersmurph.morecosmonautics.movement;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GravityPoseHandoffTest {
    @Test
    void disabledDoesNotHoldOrChangePose() {
        var handoff = new GravityPoseHandoff();
        assertFalse(handoff.pending(false));
        assertFalse(handoff.holdCompact(false, false));
    }

    @Test
    void enableWaitsForCompactBodyRotationBeforeStandingExpansion() {
        var handoff = new GravityPoseHandoff();
        assertTrue(handoff.pending(true), "Render callback must defer before the first pose tick too");
        assertTrue(handoff.holdCompact(true, false));
        assertTrue(handoff.holdCompact(true, false));
        assertFalse(handoff.holdCompact(true, true));
        assertFalse(handoff.pending(true));
    }

    @Test
    void normalShipRotationDoesNotRepeatedlyShrinkStandingPlayer() {
        var handoff = new GravityPoseHandoff();
        assertFalse(handoff.holdCompact(true, true));
        assertFalse(handoff.holdCompact(true, false));
    }

    @Test
    void hotDisableCancelsPendingHandoffAndReenableStartsFresh() {
        var handoff = new GravityPoseHandoff();
        assertTrue(handoff.holdCompact(true, false));
        assertFalse(handoff.holdCompact(false, false));
        assertFalse(handoff.pending(false));
        assertTrue(handoff.pending(true));
        assertTrue(handoff.holdCompact(true, false));
    }
}
