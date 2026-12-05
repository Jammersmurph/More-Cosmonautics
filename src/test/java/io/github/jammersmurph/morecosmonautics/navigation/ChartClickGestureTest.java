package io.github.jammersmurph.morecosmonautics.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChartClickGestureTest {
    @Test
    void twoCompletedClicksOnSameBodyPlotExactlyOnce() {
        var clicks = new ChartClickGesture();
        clicks.press(10, 20);
        assertFalse(clicks.release("earth", 10, 20, 1000));
        clicks.press(10, 20);
        assertTrue(clicks.release("earth", 10, 20, 1300));
        clicks.press(10, 20);
        assertFalse(clicks.release("earth", 10, 20, 1400));
    }

    @Test
    void dragAndReturnToBodyNeverPlot() {
        var clicks = new ChartClickGesture();
        clicks.press(10, 20);
        assertFalse(clicks.release("earth", 10, 20, 1000));
        clicks.press(10, 20);
        clicks.move(50, 20);
        assertFalse(clicks.release("earth", 10, 20, 1200));
        clicks.press(10, 20);
        assertFalse(clicks.release("earth", 10, 20, 1300));
    }

    @Test
    void differentBodyTimeoutAndBackgroundCancelDoubleClick() {
        var clicks = new ChartClickGesture();
        for (var sample : new Object[][]{{"earth", 1000L}, {"moon", 1100L}, {"moon", 2000L},
                {null, 2100L}, {"moon", 2200L}}) {
            clicks.press(0, 0);
            assertFalse(clicks.release((String) sample[0], 0, 0, (long) sample[1]));
        }
    }
}
