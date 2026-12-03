package io.github.jammersmurph.morecosmonautics.movement;

/**
 * Vertical-only input for floating players. Native travel still owns horizontal
 * movement, drag, collisions and equipment controls; this only adds a small
 * upward/downward nudge while jump or sneak is held.
 */
public final class VerticalControl {
    /** Vertical velocity added per tick while a key is held. */
    public static final double NUDGE = 0.0125;

    private VerticalControl() {}

    /**
     * Space is up, Shift is down. Holding both (or neither) adds no vertical
     * input, so opposite keys cancel instead of fighting each other.
     */
    public static int input(boolean jump, boolean shift) {
        if (jump == shift) {
            return 0;
        }
        return jump ? 1 : -1;
    }

    /** Leaves horizontal and existing drift untouched; only adds the vertical nudge. */
    public static double verticalSpeed(double current, int input) {
        return input == 0 ? current : current + input * NUDGE;
    }
}
