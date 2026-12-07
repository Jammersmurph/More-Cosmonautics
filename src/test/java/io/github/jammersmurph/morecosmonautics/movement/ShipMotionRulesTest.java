package io.github.jammersmurph.morecosmonautics.movement;

import java.util.List;
import java.util.UUID;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipMotionRulesTest {
    @Test
    void sharedUnknownOrUnloadedShipsNeverQualify() {
        UUID ship = UUID.randomUUID(), other = UUID.randomUUID();
        assertTrue(ShipMotionRules.exclusive(ship, List.of(ship), false));
        assertFalse(ShipMotionRules.exclusive(ship, List.of(ship, other), false));
        assertFalse(ShipMotionRules.exclusive(ship, List.of(ship), true));
        assertFalse(ShipMotionRules.exclusive(ship, List.of(other), false));
        assertFalse(ShipMotionRules.exclusive(ship, List.of(), false));
        assertFalse(ShipMotionRules.exclusive(null, List.of(), false));
    }

    @Test
    void brakePreservesDepartureBodyVelocityInAllThreeAxes() {
        var inherited = new Vector3d(30000, -45, 600);
        var cruise = new Vector3d(-1000, 400, 700);
        var orbital = new Vector3d(inherited).add(cruise);
        assertEquals(inherited, ShipMotionRules.brakeVelocity(orbital, cruise));
        assertEquals(new Vector3d(29000, 355, 1300), orbital);
        assertEquals(new Vector3d(-1000, 400, 700), cruise);
    }

    @Test
    void brakeRejectsInvalidMotionAndDoesNotMutateInputs() {
        assertThrows(IllegalArgumentException.class, () -> ShipMotionRules.brakeVelocity(
                new Vector3d(Double.NaN, 0, 0), new Vector3d()));
        assertThrows(IllegalArgumentException.class, () -> ShipMotionRules.brakeVelocity(
                new Vector3d(), new Vector3d(0, Double.POSITIVE_INFINITY, 0)));
    }

    @Test
    void rcsIsExcludedWithoutExcludingNormalEngines() {
        assertTrue(ShipMotionRules.rcs("rcs_thruster"));
        assertTrue(ShipMotionRules.rcs("small_rcs_thruster"));
        assertFalse(ShipMotionRules.rcs("booster_thruster"));
        assertFalse(ShipMotionRules.rcs(null));
    }
}
