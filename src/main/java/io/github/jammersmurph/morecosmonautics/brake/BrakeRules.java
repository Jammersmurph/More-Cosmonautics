package io.github.jammersmurph.morecosmonautics.brake;

/** Server-tick analog damping, independent of orbital timescale, engine thrust, mass and number of brake blocks. */
public final class BrakeRules {
    public static final double TICK_SECONDS = 1.0 / 20;
    public static final double STOP_EPSILON = 0.01;

    private BrakeRules() {}

    public static int signal(int wired, int wireless) {
        return Math.clamp(Math.max(wired, wireless), 0, 15);
    }

    /** Fraction of velocity kept. 15 is immediate; 1..14 damp continuously, 0 does nothing. */
    public static double retention(int power, double seconds) {
        int strength = Math.clamp(power, 0, 15);
        if (strength == 0 || !Double.isFinite(seconds) || seconds <= 0) return 1;
        if (strength == 15) return 0;
        return Math.exp(-0.2 * strength * seconds);
    }

    public static double settledRetention(double retention, double speed) {
        if (!Double.isFinite(retention) || retention >= 1) return 1;
        if (!Double.isFinite(speed) || speed < 0) throw new IllegalArgumentException("Invalid brake speed");
        return speed * retention <= STOP_EPSILON ? 0 : Math.max(0, retention);
    }
}
