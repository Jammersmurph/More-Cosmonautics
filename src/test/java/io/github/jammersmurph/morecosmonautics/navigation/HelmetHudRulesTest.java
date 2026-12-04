package io.github.jammersmurph.morecosmonautics.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HelmetHudRulesTest {
    @Test
    void trackingAutomaticallyRecoversFromNativeSurfaceShutdown() {
        assertTrue(HelmetHudRules.enabled(false, false, true, true));
        assertFalse(HelmetHudRules.enabled(false, false, true, false));
        assertTrue(HelmetHudRules.enabled(false, false, true, true)); // Re-enter space/re-equip.
    }

    @Test
    void explicitDisableAlwaysWinsUntilTheUserReenablesTheHud() {
        for (boolean nativeEnabled : new boolean[]{false, true}) {
            for (boolean target : new boolean[]{false, true}) {
                assertFalse(HelmetHudRules.enabled(nativeEnabled, true, target, true));
            }
        }
        assertTrue(HelmetHudRules.enabled(true, false, true, true)); // Explicit toggle back on.
    }

    @Test
    void noTargetDoesNotInventTrackingOrDisableAnOrdinaryNativeHud() {
        assertFalse(HelmetHudRules.enabled(false, false, false, true));
        assertTrue(HelmetHudRules.enabled(true, false, false, true));
    }
}
