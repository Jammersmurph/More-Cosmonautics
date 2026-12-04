package io.github.jammersmurph.morecosmonautics.client;

/** Independently authored procedural sky; no upstream textures or shader code. */
public final class HyperspaceSkyMath {
    private HyperspaceSkyMath() {}

    /** Spherical coordinates: two bright poles connected by flowing, twisting blue filaments. */
    public static int color(double polar, double azimuth, double seconds) {
        double radius = Math.max(0.002, Math.sin(polar));
        double tunnel = Math.log(radius);
        double spiral = azimuth * 11 + tunnel * 5 - seconds * 3;
        double wisps = Math.pow(0.5 + 0.5 * Math.sin(spiral
                + 1.7 * Math.sin(azimuth * 3 - tunnel * 2 + seconds)), 5);
        double fine = Math.pow(0.5 + 0.5 * Math.sin(azimuth * 37 + tunnel * 13 - seconds * 7), 12);
        double glow = Math.exp(-radius * radius * 180);
        int red = channel(5 + 28 * wisps + 13 * fine + 195 * glow);
        int green = channel(13 + 65 * wisps + 35 * fine + 235 * glow);
        int blue = channel(48 + 135 * wisps + 45 * fine + 207 * glow);
        return 0xff000000 | red << 16 | green << 8 | blue;
    }

    private static int channel(double value) {
        return (int) Math.max(0, Math.min(255, value));
    }
}
