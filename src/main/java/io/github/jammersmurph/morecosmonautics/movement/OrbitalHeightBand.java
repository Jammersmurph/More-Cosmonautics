package io.github.jammersmurph.morecosmonautics.movement;

/** Hard simulation boundary, with an inward-only escape for pre-existing out-of-band ships. */
public record OrbitalHeightBand(double lower, double upper) {
    public static final double DEFAULT_LIMIT = 10_000_000; // metres: 10,000 km
    public static final double MAX_LIMIT = 1e12;

    public OrbitalHeightBand {
        if (!Double.isFinite(lower) || !Double.isFinite(upper) || lower > upper) {
            throw new IllegalArgumentException("Invalid orbital height band");
        }
    }

    public OrbitalHeightBand include(double centre, double clearance) {
        if (!Double.isFinite(centre) || !Double.isFinite(clearance) || clearance < 0) {
            throw new IllegalArgumentException("Invalid planet clearance");
        }
        return new OrbitalHeightBand(Math.min(lower, centre - clearance), Math.max(upper, centre + clearance));
    }

    public double constrain(double start, double destination) {
        return Math.max(Math.min(lower, start), Math.min(Math.max(upper, start), destination));
    }

    public double velocity(double height, double verticalSpeed) {
        return height >= upper && verticalSpeed > 0 || height <= lower && verticalSpeed < 0 ? 0 : verticalSpeed;
    }
}
