package io.github.jammersmurph.morecosmonautics.movement;

/**
 * Independent zero-gravity math, with no game classes so it can be unit tested.
 * Distances are blocks, time is ticks. This does not change ship physics.
 */
public final class DriftPhysics {
    public static final double RESTITUTION = 0.25;
    public static final double TANGENTIAL_RETENTION = 0.9;
    public static final double MIN_REBOUND = 0.02;

    private DriftPhysics() {}

    public record Motion(double x, double y, double z) {
        public double speed() {
            return Math.sqrt(x * x + y * y + z * z);
        }

    }

    public static Motion collide(Motion incoming, Motion remaining, boolean collision) {
        if (!collision) {
            return remaining;
        }
        // Infer the contact normal from velocity removed by Minecraft/Sable's collision
        // resolver. Unlike axis flags alone, this also supports oblique ship surfaces.
        Motion removed = new Motion(incoming.x - remaining.x,
                incoming.y - remaining.y, incoming.z - remaining.z);
        double normalSpeed = removed.speed();
        if (normalSpeed < 1.0e-8) {
            return remaining;
        }
        double rebound = normalSpeed >= MIN_REBOUND ? RESTITUTION : 0.0;
        return new Motion(
                remaining.x * TANGENTIAL_RETENTION - removed.x * rebound,
                remaining.y * TANGENTIAL_RETENTION - removed.y * rebound,
                remaining.z * TANGENTIAL_RETENTION - removed.z * rebound);
    }
}
