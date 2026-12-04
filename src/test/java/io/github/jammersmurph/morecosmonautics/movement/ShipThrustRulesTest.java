package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipThrustRulesTest {
    @Test
    void requiresExactDeepSpaceDimensionAndServerSide() {
        assertEquals(100, ShipThrustRules.multiplier("rocketnautics:deep_space", true, false, 100));
        for (String dimension : new String[]{"minecraft:overworld", "rocketnautics:moon",
                "morecosmonautics_worlds:vesper", "astronautics:space", "other:deep_space", ""}) {
            assertEquals(1, ShipThrustRules.multiplier(dimension, true, false, 100), dimension);
        }
        assertEquals(1, ShipThrustRules.multiplier(null, true, false, 100));
        assertEquals(1, ShipThrustRules.multiplier("rocketnautics:deep_space", false, false, 100));
    }

    @Test
    void rcsAndFineAttitudeControlRemainNativeIncludingPropulsionSingleRcs() {
        assertTrue(ShipThrustRules.isRcs("rcs_thruster"));
        assertTrue(ShipThrustRules.isRcs("single_rcs_thruster"));
        assertFalse(ShipThrustRules.isRcs("rocket_thruster"));
        assertFalse(ShipThrustRules.isRcs("creative_thruster"));
        assertFalse(ShipThrustRules.isRcs(null));
        assertEquals(1, ShipThrustRules.multiplier("rocketnautics:deep_space", true, true, 100));
    }

    @Test
    void forwardReverseAndVectorThrustScaleWithoutChangingDirectionOrNativeSample() {
        for (Vector3d impulse : new Vector3d[]{new Vector3d(2, 0, 0), new Vector3d(-2, 0, 0),
                new Vector3d(0, -3, 0), new Vector3d(1, -2, 3)}) {
            Vector3d original = new Vector3d(impulse);
            Vector3dc scaled = ShipThrustRules.scale(impulse, 100);
            assertEquals(new Vector3d(original).mul(100), scaled);
            assertEquals(original, impulse);
            assertNotSame(impulse, scaled);
        }
    }

    @Test
    void disableAndInvalidSettingsRetainNativeImpulseAndNeverFabricateIdleThrust() {
        Vector3d impulse = new Vector3d(1, 2, 3);
        assertSame(impulse, ShipThrustRules.scale(impulse, 1));
        for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -100, 0}) {
            assertEquals(1, ShipThrustRules.multiplier("rocketnautics:deep_space", true, false, value));
        }
        assertEquals(1000, ShipThrustRules.multiplier("rocketnautics:deep_space", true, false, 10000));
        assertEquals(new Vector3d(), ShipThrustRules.scale(new Vector3d(), 100));
        var overflow = new Vector3d(Double.MAX_VALUE, 0, 0);
        assertSame(overflow, ShipThrustRules.scale(overflow, 100));
    }
}
