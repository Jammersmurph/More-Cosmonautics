package io.github.jammersmurph.morecosmonautics.warp;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WarpDepartureRulesTest {
    @Test
    void deepSpaceCanDepart() {
        assertTrue(WarpDepartureRules.canDepart("rocketnautics:deep_space"));
    }

    @Test
    void planetaryAndOrdinaryDimensionsCannotDepart() {
        for (String source : new String[]{"minecraft:overworld", "rocketnautics:moon",
                "minecraft:the_nether", "minecraft:the_end", "other:deep_space", "astronautics:space"}) {
            assertFalse(WarpDepartureRules.canDepart(source), source);
        }
    }

    @Test
    void malformedOrMissingSourceDoesNotEnableWarp() {
        assertFalse(WarpDepartureRules.canDepart(null));
        assertFalse(WarpDepartureRules.canDepart(""));
        assertFalse(WarpDepartureRules.canDepart("deep_space"));
    }
}
