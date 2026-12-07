package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Actual solver contact for one move only, not a sticky floor lease or a standing brake. */
public final class FloorContact {
    private final Vector3d normal = new Vector3d();
    private double alignment = 0.6;
    private boolean present;

    public void beginMove() {
        present = false;
        alignment = 0.6; // Same floor classification threshold as native Sable.
    }

    public void record(Vector3dc surfaceNormal, Vector3dc floorUp) {
        double length = surfaceNormal.length();
        double upLength = floorUp.length();
        if (!Double.isFinite(length) || !Double.isFinite(upLength) || length < 1.0e-9 || upLength < 1.0e-9) return;
        double dot = surfaceNormal.dot(floorUp) / (length * upLength);
        if (!Double.isFinite(dot) || dot <= alignment) return;
        normal.set(surfaceNormal).div(length);
        alignment = dot;
        present = true;
    }

    public boolean supports(Vector3dc motion) {
        // Touching a floor must not cancel a native jump or attach an airborne player.
        return present && motion.dot(normal) <= 1.0e-8;
    }

    public Vector3d resolve(Vector3dc motion) {
        Vector3d result = new Vector3d(motion);
        if (!present) return result;
        double inward = result.dot(normal);
        return inward < 0 ? result.fma(-inward, normal) : result;
    }

    public Vector3d normal() {
        return new Vector3d(normal);
    }
}
