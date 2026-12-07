package io.github.jammersmurph.morecosmonautics.movement;

import java.util.UUID;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class ShipMotionRules {
    private ShipMotionRules() {}

    public static boolean exclusive(UUID ship, java.util.Collection<UUID> loaded, boolean unknownUnloaded) {
        return ship != null && !unknownUnloaded && loaded.size() == 1 && loaded.contains(ship);
    }

    public static boolean rcs(String path) {
        return path != null && (path.equals("rcs_thruster") || path.endsWith("_rcs_thruster"));
    }

    /** Cancel only cruise, retaining inherited departure-body velocity in the same frame. */
    public static Vector3d brakeVelocity(Vector3dc orbital, Vector3dc departureRelativeCruise) {
        Vector3d result = new Vector3d(orbital).sub(departureRelativeCruise);
        if (!result.isFinite()) throw new IllegalArgumentException("Non-finite orbital brake");
        return result;
    }
}
