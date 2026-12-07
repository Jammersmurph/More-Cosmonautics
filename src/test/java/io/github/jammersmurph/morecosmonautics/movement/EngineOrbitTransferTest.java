package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.navigation.NavigationMath.Vector;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EngineOrbitTransferTest {
    @Test
    void transfersOnlyAcceptedDeltaAndRemovesItLocallyFirst() throws Exception {
        var calls = new ArrayList<String>();
        var local = new ArrayList<Vector>();
        var orbital = new ArrayList<Vector>();
        assertTrue(EngineOrbitTransfer.commit(new Vector(100, 20, -30), new Vector(97, 22, -29),
                delta -> { calls.add("local"); local.add(delta); },
                delta -> { calls.add("orbit"); orbital.add(delta); }));
        assertEquals(List.of("local", "orbit"), calls);
        assertEquals(new Vector(3, -2, -1), local.getFirst());
        assertEquals(new Vector(-3, 2, 1), orbital.getFirst());
    }

    @Test
    void rejectedOrNonFiniteChangesNeverReachEitherLedger() throws Exception {
        for (Vector after : List.of(new Vector(1, 2, 3), new Vector(Double.NaN, 2, 3),
                new Vector(1, Double.POSITIVE_INFINITY, 3))) {
            assertFalse(EngineOrbitTransfer.commit(new Vector(1, 2, 3), after,
                    delta -> fail("local write"), delta -> fail("orbital write")));
        }
    }

    @Test
    void rejectedExportRestoresLocalTranslation() {
        var local = new ArrayList<Vector>();
        assertThrows(ReflectiveOperationException.class, () -> EngineOrbitTransfer.commit(
                Vector.ZERO, new Vector(4, -5, 6), local::add,
                delta -> { throw new ReflectiveOperationException("Rejected"); }));
        assertEquals(List.of(new Vector(-4, 5, -6), new Vector(4, -5, 6)), local);
    }

    @Test
    void localRemovalFailureNeverExports() {
        assertThrows(ReflectiveOperationException.class, () -> EngineOrbitTransfer.commit(
                Vector.ZERO, new Vector(1, 0, 0),
                delta -> { throw new ReflectiveOperationException("Frozen"); },
                delta -> fail("Must retain native handling")));
    }
}
