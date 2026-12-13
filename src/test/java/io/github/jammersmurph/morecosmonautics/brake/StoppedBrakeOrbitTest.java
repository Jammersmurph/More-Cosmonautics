package io.github.jammersmurph.morecosmonautics.brake;

import dev.devce.rocketnautics.shaded.hipparchus.geometry.euclidean.threed.Vector3D;
import dev.devce.rocketnautics.shaded.orekit.frames.Frame;
import dev.devce.rocketnautics.shaded.orekit.orbits.KeplerianOrbit;
import dev.devce.rocketnautics.shaded.orekit.time.AbsoluteDate;
import dev.devce.rocketnautics.shaded.orekit.utils.TimeStampedPVCoordinates;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StoppedBrakeOrbitTest {
    private static final Vector3D POSITION = new Vector3D(1e9, 0, 0);
    private static final double MU = 1e15;
    private static TimeStampedPVCoordinates pv(Vector3D velocity) {
        return new TimeStampedPVCoordinates(AbsoluteDate.J2000_EPOCH, POSITION, velocity);
    }

    @Test
    void realNativeOrbitRejectsZeroVelocityButTheBrakeCanRepresentItExactly() {
        var coordinates = pv(Vector3D.ZERO);
        assertThrows(RuntimeException.class, () -> new KeplerianOrbit(coordinates, Frame.getRoot(), MU));
        var stopped = new StoppedBrakeOrbit(coordinates, Frame.getRoot(), MU, true);
        assertEquals(POSITION, stopped.getPosition());
        assertEquals(Vector3D.ZERO, stopped.getPVCoordinates().getVelocity());
        assertTrue(Double.isFinite(stopped.getA()));
    }

    @Test
    void fullStopHoldsPositionThroughPositivePausedAndReverseClockStepsWithoutFreezingDate() {
        var stopped = new StoppedBrakeOrbit(pv(Vector3D.ZERO), Frame.getRoot(), MU, true);
        for (double seconds : new double[]{0, 0.05, 1, 1000, -0.05, -1000}) {
            var shifted = stopped.shiftedBy(seconds);
            assertEquals(POSITION, shifted.getPosition());
            assertEquals(Vector3D.ZERO, shifted.getPVCoordinates().getVelocity());
            assertEquals(seconds, shifted.getDate().durationFrom(stopped.getDate()), 1e-10);
            assertEquals(POSITION, stopped.getPVCoordinates(shifted.getDate(), Frame.getRoot()).getPosition());
        }
    }

    @Test
    void releasingDoesNotRestoreOldMomentumAndAllowsGravityAgain() {
        var stopped = new StoppedBrakeOrbit(pv(new Vector3D(1, 2, 3)), Frame.getRoot(), MU, true);
        var released = stopped.released();
        assertFalse(released.held());
        assertEquals(Vector3D.ZERO, released.getPVCoordinates().getVelocity());
        var fallen = released.shiftedBy(0.05);
        assertTrue(fallen.getPosition().getX() < POSITION.getX());
        assertEquals(-0.00005, fallen.getPVCoordinates().getVelocity().getX(), 1e-10);
        assertEquals(0, fallen.getPosition().getY());
        assertEquals(0, fallen.getPosition().getZ());
    }

    @Test
    void ordinaryNonradialOrbitConstructionStillDelegatesToNativeCode() {
        var coordinates = pv(new Vector3D(0, 1000, 0));
        var nativeOrbit = new KeplerianOrbit(coordinates, Frame.getRoot(), MU);
        boolean[] delegated = {false};
        assertSame(nativeOrbit, BrakeOrbitFactory.create(coordinates, Frame.getRoot(), MU, args -> {
            delegated[0] = true;
            return nativeOrbit;
        }));
        assertTrue(delegated[0]);
    }

    @Test
    void stoppedCoordinatesReloadAndClientPredictionsReceiveTheHeldState() {
        var coordinates = pv(Vector3D.ZERO);
        var decoded = (StoppedBrakeOrbit) BrakeOrbitFactory.create(coordinates, Frame.getRoot(), MU,
                args -> fail("A saved zero orbit cannot go through the singular native constructor"));
        var server = new State(new StoppedBrakeOrbit(coordinates, Frame.getRoot(), MU, true));
        var client = new State(decoded);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            BrakeOrbitFactory.write(server, buffer);
            BrakeOrbitFactory.read(client, buffer);
            assertTrue(((StoppedBrakeOrbit) client.orbit).held());
            assertEquals(POSITION, client.orbit.shiftedBy(1).getPosition());
            BrakeOrbitFactory.release(client);
            assertFalse(((StoppedBrakeOrbit) client.orbit).held());
            assertEquals(Vector3D.ZERO, client.orbit.getPVCoordinates().getVelocity());
        } finally { buffer.release(); }
    }

    private static class State implements BrakeOrbitAccess {
        KeplerianOrbit orbit;
        State(KeplerianOrbit orbit) { this.orbit = orbit; }
        @Override public KeplerianOrbit morecosmonautics$brakeOrbit() { return orbit; }
        @Override public void morecosmonautics$brakeOrbit(KeplerianOrbit orbit) { this.orbit = orbit; }
    }
}
