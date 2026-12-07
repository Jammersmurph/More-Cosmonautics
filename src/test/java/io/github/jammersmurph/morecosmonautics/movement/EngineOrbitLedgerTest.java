package io.github.jammersmurph.morecosmonautics.movement;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EngineOrbitLedgerTest {
    @Test
    void accumulatesEngineTranslationOnceWithoutMutatingNativeSamples() {
        var ledger = new EngineOrbitLedger();
        Object ship = new Object();
        var impulse = new Vector3d(1, 2, 3);
        ledger.add(ship, null, impulse);
        ledger.add(ship, null, impulse);
        var pending = ledger.take();
        assertSame(ship, pending.ship());
        assertEquals(new Vector3d(2, 4, 6), pending.impulse());
        assertEquals(new Vector3d(1, 2, 3), impulse);
        assertNull(ledger.take());
    }

    @Test
    void mixedShipsAndInvalidSamplesFailClosedUntilReset() {
        var ledger = new EngineOrbitLedger();
        ledger.add(new Object(), null, new Vector3d(1, 0, 0));
        ledger.add(new Object(), null, new Vector3d(1, 0, 0));
        assertNull(ledger.take());
        ledger.add(new Object(), null, new Vector3d(Double.NaN, 0, 0));
        assertNull(ledger.take());
        ledger.add(new Object(), null, new Vector3d(1, 0, 0));
        assertNotNull(ledger.take());
        ledger.add(new Object(), null, new Vector3d(1, 0, 0));
        ledger.clear();
        assertNull(ledger.take());
    }
}
