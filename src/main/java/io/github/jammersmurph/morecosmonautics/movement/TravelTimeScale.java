package io.github.jammersmurph.morecosmonautics.movement;

/**
 * Bounds for interplanetary time compression (never automatic planetary-flight compression).
 *
 * <p>Cosmonautics advances each instance's universe clock independently. Raising that
 * clock's timescale covers the same universe distances in less real time. It also
 * accelerates orbital gravity relative to real-time engine ticks, so automatic
 * compression must be limited to stellar frames by {@link TravelTimeControl} and
 * the compatibility bridge. Atmosphere/transition thresholds remain untouched.</p>
 */
public final class TravelTimeScale {
    public static final int MIN_TIMESCALE = 1;
    public static final int MAX_TIMESCALE = 1000;

    private TravelTimeScale() {}

    public static int clamp(int value) {
        return Math.max(MIN_TIMESCALE, Math.min(MAX_TIMESCALE, value));
    }

    /**
     * Returns the timescale to use for an instance that still has Cosmonautics' native
     * default. Any explicit non-default value (including a player's {@code /rn timescale}
     * override) is preserved, and a configured value of 1 disables the feature.
     */
    public static int defaultedTimescale(int current, int configured) {
        int safeConfigured = clamp(configured);
        if (safeConfigured <= MIN_TIMESCALE || current != MIN_TIMESCALE) {
            return current;
        }
        return safeConfigured;
    }
}
