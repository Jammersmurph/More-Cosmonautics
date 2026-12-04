package io.github.jammersmurph.morecosmonautics.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapPointerCaptureTest {
    @Test
    void dragStartedOnMapRemainsCapturedUntilMatchingReleaseEvenOutsideViewport() {
        var pointer = new MapPointerCapture();
        assertTrue(pointer.begin(true, false, 0));
        assertTrue(pointer.owns(0));
        assertTrue(pointer.pans(0));
        // Drag/release ownership no longer depends on the current cursor coordinates.
        assertFalse(pointer.release(1));
        assertTrue(pointer.pans(0));
        assertTrue(pointer.release(0));
        assertFalse(pointer.owns(0));
        assertFalse(pointer.pans(0));
    }

    @Test
    void inventoryGesturesAndCarriedStacksAreNeverCapturedAsMapPanning() {
        var pointer = new MapPointerCapture();
        assertFalse(pointer.begin(false, false, 0));
        assertFalse(pointer.owns(0));
        assertFalse(pointer.begin(true, true, 0));
        assertFalse(pointer.owns(0));
        assertFalse(pointer.begin(true, false, 2));
    }

    @Test
    void rightClickInspectCapturesReleaseButDoesNotPan() {
        var pointer = new MapPointerCapture();
        assertTrue(pointer.begin(true, false, 1));
        assertTrue(pointer.owns(1));
        assertFalse(pointer.pans(1));
        assertFalse(pointer.pans(0));
        assertTrue(pointer.release(1));
        assertFalse(pointer.owns(1));
    }

    @Test
    void resizingOrReinitializingTheScreenClearsAnyOldGesture() {
        var pointer = new MapPointerCapture();
        pointer.begin(true, false, 0);
        pointer.clear();
        assertFalse(pointer.pans(0));
        assertFalse(pointer.release(0));
    }
}
