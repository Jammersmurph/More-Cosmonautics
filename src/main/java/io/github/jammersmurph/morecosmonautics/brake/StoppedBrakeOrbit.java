package io.github.jammersmurph.morecosmonautics.brake;

import dev.devce.rocketnautics.shaded.hipparchus.geometry.euclidean.threed.Vector3D;
import dev.devce.rocketnautics.shaded.orekit.frames.Frame;
import dev.devce.rocketnautics.shaded.orekit.orbits.KeplerianOrbit;
import dev.devce.rocketnautics.shaded.orekit.orbits.PositionAngleType;
import dev.devce.rocketnautics.shaded.orekit.time.AbsoluteDate;
import dev.devce.rocketnautics.shaded.orekit.time.TimeOffset;
import dev.devce.rocketnautics.shaded.orekit.utils.TimeStampedPVCoordinates;

/**
 * A brake-created zero-angular-momentum state cannot be represented by Keplerian elements.
 * Keep real Cartesian coordinates rather than inventing a sideways velocity or restoring old momentum.
 * Normal, nonradial native orbits never use this adapter.
 */
public final class StoppedBrakeOrbit extends KeplerianOrbit {
    private final TimeStampedPVCoordinates coordinates;
    private final boolean held;

    public StoppedBrakeOrbit(TimeStampedPVCoordinates coordinates, Frame frame, double mu, boolean held) {
        // A valid superclass seed is only structural; all Cartesian reads/shifts use the actual state below.
        super(Math.max(1, coordinates.getPosition().getNorm()), 0, 0, 0, 0, 0,
                PositionAngleType.TRUE, frame, coordinates.getDate(), mu);
        this.coordinates = held ? new TimeStampedPVCoordinates(coordinates.getDate(), coordinates.getPosition(),
                Vector3D.ZERO) : coordinates;
        this.held = held;
    }

    public StoppedBrakeOrbit released() {
        return held ? new StoppedBrakeOrbit(coordinates, getFrame(), getMu(), false) : this;
    }

    public boolean held() { return held; }

    @Override public TimeStampedPVCoordinates getPVCoordinates() { return coordinates; }
    @Override public Vector3D getPosition() { return coordinates.getPosition(); }
    @Override public TimeStampedPVCoordinates getPVCoordinates(Frame frame) {
        return getPVCoordinates(getDate(), frame);
    }
    @Override public Vector3D getPosition(Frame frame) { return getPVCoordinates(frame).getPosition(); }
    @Override public Vector3D getPosition(AbsoluteDate date, Frame frame) {
        return getPVCoordinates(date, frame).getPosition();
    }
    @Override public TimeStampedPVCoordinates getPVCoordinates(AbsoluteDate date, Frame frame) {
        var result = shiftedBy(date.durationFrom(getDate())).getPVCoordinates();
        return frame == getFrame() ? result
                : getFrame().getTransformTo(frame, date).transformPVCoordinates(result);
    }
    @Override public StoppedBrakeOrbit shiftedBy(TimeOffset dt) { return shiftedBy(dt.toDouble()); }
    @Override public StoppedBrakeOrbit shiftedBy(double seconds) {
        if (seconds == 0) return this;
        Vector3D p = coordinates.getPosition(), v = coordinates.getVelocity();
        if (!held) {
            // Radial free fall after release. Native Keplerian propagation is singular at zero momentum.
            // RK4 is confined to this degenerate brake-created state; ordinary orbits remain entirely native.
            double scale = Math.sqrt(p.getNorm() * p.getNorm() * p.getNorm() / getMu()) / 64;
            int steps = (int) Math.min(4096, Math.max(1, Math.ceil(Math.abs(seconds) / Math.max(0.001, scale))));
            double h = seconds / steps;
            for (int i = 0; i < steps; i++) {
                Vector3D a1 = acceleration(p);
                Vector3D v2 = v.add(a1.scalarMultiply(h / 2));
                Vector3D a2 = acceleration(p.add(v.scalarMultiply(h / 2)));
                Vector3D v3 = v.add(a2.scalarMultiply(h / 2));
                Vector3D a3 = acceleration(p.add(v2.scalarMultiply(h / 2)));
                Vector3D v4 = v.add(a3.scalarMultiply(h));
                Vector3D a4 = acceleration(p.add(v3.scalarMultiply(h)));
                p = p.add(v.add(v2.scalarMultiply(2)).add(v3.scalarMultiply(2)).add(v4).scalarMultiply(h / 6));
                v = v.add(a1.add(a2.scalarMultiply(2)).add(a3.scalarMultiply(2)).add(a4).scalarMultiply(h / 6));
            }
        }
        var pv = new TimeStampedPVCoordinates(getDate().shiftedBy(seconds), p, held ? Vector3D.ZERO : v);
        return new StoppedBrakeOrbit(pv, getFrame(), getMu(), held);
    }

    private Vector3D acceleration(Vector3D p) {
        double r = p.getNorm();
        if (!Double.isFinite(r) || r <= 0) throw new IllegalStateException("Invalid radial brake position");
        return p.scalarMultiply(-getMu() / (r * r * r));
    }

    @Override public double getA() {
        if (coordinates == null) return super.getA(); // The superclass constructor dispatches isElliptical().
        double r = coordinates.getPosition().getNorm();
        return 1 / (2 / r - coordinates.getVelocity().getNormSq() / getMu());
    }
    @Override public double getE() { return coordinates == null ? super.getE() : 1; }
    @Override public double getI() { return coordinates == null ? super.getI() : 0; } // No radial orbital plane.
}
