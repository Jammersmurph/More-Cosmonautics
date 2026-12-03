package io.github.jammersmurph.morecosmonautics.movement;

import org.junit.jupiter.api.Test;

import static io.github.jammersmurph.morecosmonautics.movement.DriftPhysics.*;
import static org.junit.jupiter.api.Assertions.*;

class DriftPhysicsTest {
    private static final Motion ZERO = new Motion(0, 0, 0);

    @Test
    void wallImpactReboundsAndRetainsSlidingMotion() {
        Motion result = collide(new Motion(0.2, 0.1, 0.3), new Motion(0, 0.1, 0.3), true);
        assertEquals(-0.05, result.x(), 1.0e-12);
        assertEquals(0.09, result.y(), 1.0e-12);
        assertEquals(0.27, result.z(), 1.0e-12);
        assertTrue(result.speed() < new Motion(0.2, 0.1, 0.3).speed());
    }

    @Test
    void lowSpeedContactSettlesInsteadOfChattering() {
        assertEquals(ZERO, collide(new Motion(0, -0.005, 0), ZERO, true));
    }

    @Test
    void noCollisionDoesNotApplyDragOrRebound() {
        Motion incoming = new Motion(0.2, 0.1, -0.3);
        assertEquals(incoming, collide(incoming, incoming, false));
        assertEquals(incoming, collide(incoming, incoming, true));
    }

    @Test
    void obliqueSurfaceReboundsAlongRemovedNormal() {
        Motion result = collide(new Motion(0.2, 0.2, 0), ZERO, true);
        assertEquals(-0.05, result.x(), 1.0e-12);
        assertEquals(-0.05, result.y(), 1.0e-12);
    }

    @Test
    void onlyExactCosmonauticsDeepSpaceDimensionMatches() {
        assertTrue(SpaceRules.isDeepSpace("rocketnautics:deep_space"));
        for (String dimension : new String[]{"minecraft:overworld", "minecraft:the_nether",
                "minecraft:the_end", "rocketnautics:moon", "other:deep_space", "astronautics:space"}) {
            assertFalse(SpaceRules.isDeepSpace(dimension));
        }
    }
}
