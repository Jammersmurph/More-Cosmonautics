package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FloorContactTest {
    private static Vector3d tracedUp() {
        return new Vector3d(-0.1242, 0.01732, 0.9921).normalize();
    }

    @Test
    void recordedNearlySidewaysFloorStopsTheAccumulatedInwardSpeed() {
        var contact = new FloorContact();
        Vector3d up = tracedUp();
        contact.record(up, up);
        Vector3d velocity = new Vector3d(0.10790257141620421, -0.02410047404069275, -0.8616106730244605);
        assertTrue(velocity.dot(up) < -0.8, "Recorded failure had large inward floor speed");
        assertTrue(contact.supports(velocity));
        Vector3d resolved = contact.resolve(velocity);
        assertEquals(0, resolved.dot(up), 1.0e-12);
        Vector3d tangentBefore = new Vector3d(velocity).fma(-velocity.dot(up), up);
        assertEquals(0, resolved.distance(tangentBefore), 1.0e-12);
    }

    @Test
    void floorSpeedDoesNotBuildAcrossRepeatedStandingContacts() {
        var contact = new FloorContact();
        Vector3d up = tracedUp();
        Vector3d velocity = new Vector3d();
        for (int tick = 0; tick < 1000; tick++) {
            contact.beginMove();
            contact.record(up, up);
            velocity.fma(-0.0784, up);
            assertTrue(contact.supports(velocity));
            velocity = contact.resolve(velocity);
            assertEquals(0, velocity.length(), 1.0e-10);
        }
    }

    @Test
    void noActualContactMeansNoGroundingOrVelocityChange() {
        var contact = new FloorContact();
        Vector3d falling = new Vector3d(tracedUp()).mul(-0.8);
        assertFalse(contact.supports(falling));
        assertEquals(falling, contact.resolve(falling));
        contact.record(tracedUp(), tracedUp());
        contact.beginMove();
        assertFalse(contact.supports(falling), "Contacts must expire at every move, not follow a player into the air");
        assertEquals(falling, contact.resolve(falling));
    }

    @Test
    void wallsAndCeilingsCannotBecomeFloorSupport() {
        var contact = new FloorContact();
        Vector3d up = tracedUp();
        Vector3d wall = new Vector3d(up).cross(0, 1, 0).normalize();
        contact.record(wall, up);
        contact.record(new Vector3d(up).negate(), up);
        Vector3d falling = new Vector3d(up).negate();
        assertFalse(contact.supports(falling));
        assertEquals(falling, contact.resolve(falling));
    }

    @Test
    void nativeJumpAwayFromFloorIsNeitherGroundedNorCancelled() {
        var contact = new FloorContact();
        Vector3d up = tracedUp();
        contact.record(up, up);
        Vector3d jumping = new Vector3d(up).mul(0.42);
        assertFalse(contact.supports(jumping));
        assertEquals(jumping, contact.resolve(jumping));
    }

    @Test
    void retainWalkMomentumOnTheActualSurfaceWithoutStandingBrakes() {
        var contact = new FloorContact();
        Vector3d up = tracedUp();
        Vector3d walking = new Vector3d(up).cross(0, 1, 0).normalize().mul(0.3);
        Vector3d before = new Vector3d(walking).fma(-0.08, up);
        contact.record(up, up);
        assertEquals(0, walking.distance(contact.resolve(before)), 1.0e-12);
        assertEquals(new Vector3d(walking).fma(-0.08, up), before);
    }

    @Test
    void invalidContactCannotSupplySupport() {
        var contact = new FloorContact();
        Vector3d up = tracedUp();
        contact.record(new Vector3d(Double.NaN, 0, 0), up);
        contact.record(new Vector3d(), up);
        contact.record(up, new Vector3d());
        assertFalse(contact.supports(new Vector3d()));
    }
}
