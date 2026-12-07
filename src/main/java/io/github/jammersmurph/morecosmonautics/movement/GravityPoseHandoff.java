package io.github.jammersmurph.morecosmonautics.movement;

/** Per-player transient handoff; never changes coordinates, speed or saved state. */
public final class GravityPoseHandoff {
    private boolean observed;
    private boolean pending;

    public boolean pending(boolean enabled) {
        return enabled && (!observed || pending);
    }

    public boolean holdCompact(boolean enabled, boolean aligned) {
        if (!enabled) {
            observed = false;
            pending = false;
            return false;
        }
        if (!observed) {
            observed = true;
            pending = true;
        }
        if (pending && aligned) pending = false;
        return pending;
    }
}
