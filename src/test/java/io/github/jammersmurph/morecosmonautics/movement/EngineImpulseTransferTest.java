package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EngineImpulseTransferTest {
    @Test
    void transfersSignedBrakingAndSidewaysDeltasExactlyOnceWithoutChangingTotalMomentum() throws Exception {
        for (Vector delta : List.of(new Vector(10, 0, 0), new Vector(-10, 0, 0),
                new Vector(0, 5, 0), new Vector(0, 0, -7))) {
            Vector initial = new Vector(100, 20, 30);
            Vector[] local = {initial.add(delta)}, orbit = {Vector.ZERO};
            assertTrue(EngineImpulseTransfer.commit(initial, local[0],
                    change -> local[0] = local[0].add(change), change -> orbit[0] = orbit[0].add(change)));
            assertEquals(initial, local[0]);
            assertEquals(delta, orbit[0]);
            assertEquals(initial.add(delta), local[0].add(orbit[0]));
        }
    }

    @Test
    void frozenOrRejectedNativeForceNeverBecomesAnOrbitalImpulse() throws Exception {
        assertFalse(EngineImpulseTransfer.commit(Vector.ZERO, Vector.ZERO,
                ignored -> fail("No local change allowed"), ignored -> fail("No orbital change allowed")));
        assertFalse(EngineImpulseTransfer.commit(Vector.ZERO, new Vector(Double.NaN, 0, 0),
                ignored -> fail("Bad samples must be ignored"), ignored -> fail("Bad samples must be ignored")));
    }

    @Test
    void failedExportRestoresNativeTranslation() {
        Vector before = new Vector(100, 0, 0), after = new Vector(90, 5, 0);
        Vector[] local = {after};
        assertThrows(ReflectiveOperationException.class, () -> EngineImpulseTransfer.commit(before, after,
                delta -> local[0] = local[0].add(delta),
                ignored -> { throw new ReflectiveOperationException("export failed"); }));
        assertEquals(after, local[0]);
    }

    @Test
    void queuedEngineTagsAccumulateThenDisappearOnApplicationOrNativeReset() {
        var batch = new EngineImpulseBatch();
        Object ship = new Object();
        batch.add(ship, null, new Vector3d(10, 0, 0));
        batch.add(ship, null, new Vector3d(-2, 5, 0));
        var pending = batch.take();
        assertSame(ship, pending.ship());
        assertEquals(new Vector3d(8, 5, 0), pending.impulse());
        assertNull(batch.take());
        batch.add(ship, null, new Vector3d(0, 10, 0));
        batch.clear();
        assertNull(batch.take());
        // A later native step cannot replay an old engine's impulse.
        assertEquals(new Vector3d(8, 5, 0), pending.impulse());
    }
}
