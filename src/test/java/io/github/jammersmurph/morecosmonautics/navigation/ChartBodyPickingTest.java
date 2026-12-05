package io.github.jammersmurph.morecosmonautics.navigation;

import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChartBodyPickingTest {
    @Test
    void cubeCornersArePickableButSphereCornersAreNot() {
        assertTrue(ChartBodyPicking.hit(9, 9, 10, false, new Quaternionf()));
        assertFalse(ChartBodyPicking.hit(9, 9, 10, true, new Quaternionf()));
        assertFalse(ChartBodyPicking.hit(11, 0, 10, false, new Quaternionf()));
    }

    @Test
    void rotatedCubeUsesItsVisibleSilhouette() {
        var rotation = new Quaternionf().rotateZ((float) (Math.PI / 4));
        assertTrue(ChartBodyPicking.hit(13, 0, 10, false, rotation));
        assertFalse(ChartBodyPicking.hit(9, 9, 10, false, rotation));
    }

    @Test
    void degenerateMarkersCannotBePicked() {
        assertFalse(ChartBodyPicking.hit(0, 0, 0, false, new Quaternionf()));
        assertFalse(ChartBodyPicking.hit(Double.NaN, 0, 10, true, new Quaternionf()));
    }
}
