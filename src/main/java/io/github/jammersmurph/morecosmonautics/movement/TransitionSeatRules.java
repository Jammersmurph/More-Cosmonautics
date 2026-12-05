package io.github.jammersmurph.morecosmonautics.movement;

import java.util.UUID;

/** Bounded recovery of an existing seat relationship, never automatic boarding of a new seat. */
public final class TransitionSeatRules {
    public static final int TIMEOUT_TICKS = 100;
    private TransitionSeatRules() {}

    public static boolean retry(int age, boolean sameDestination, boolean alive,
            boolean deliberateDismount, boolean onDifferentVehicle, double distanceFromArrival) {
        return age >= 0 && age <= TIMEOUT_TICKS && sameDestination && alive && !deliberateDismount
                && !onDifferentVehicle && Double.isFinite(distanceFromArrival) && distanceFromArrival <= 16;
    }

    public static boolean resync(int age) {
        return age == 1 || age == 3 || age == 8 || age == 20 || age == 40;
    }

    public static boolean matchingHost(UUID transferringShip, UUID capturedVehicleHost) {
        return transferringShip != null && transferringShip.equals(capturedVehicleHost);
    }
}
