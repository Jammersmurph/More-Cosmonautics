package io.github.jammersmurph.morecosmonautics.navigation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChartOrbitCameraTest {
    private static final StarMapBody.Point ZERO = new StarMapBody.Point(0, 0, 0);

    @Test
    void preservesThreeDimensionalLengthAndHeight() {
        var camera = new ChartOrbitCamera();
        var view = camera.rotate(new StarMapBody.Point(3, 4, 12), ZERO);
        assertEquals(13, Math.sqrt(view.x() * view.x() + view.y() * view.y() + view.depth() * view.depth()), 1e-10);
        var above = camera.rotate(new StarMapBody.Point(0, 10, 0), ZERO);
        assertNotEquals(0, above.y());
        assertNotEquals(0, above.depth());
    }

    @Test
    void subtractsAstronomicalOriginBeforeRotation() {
        var camera = new ChartOrbitCamera();
        var origin = new StarMapBody.Point(1e12, -1e12, 1e12);
        assertEquals(camera.rotate(new StarMapBody.Point(3, 4, 12), ZERO),
                camera.rotate(new StarMapBody.Point(1e12 + 3, -1e12 + 4, 1e12 + 12), origin));
    }

    @Test
    void orbitIsBoundedAndInvalidInputCannotPoisonIt() {
        var camera = new ChartOrbitCamera();
        camera.orbit(400, 10000);
        assertEquals(Math.PI / 2, camera.pitch());
        assertTrue(Math.abs(camera.yaw()) <= Math.PI);
        double yaw = camera.yaw();
        camera.orbit(Double.NaN, 5);
        assertEquals(yaw, camera.yaw());
        camera.orbit(1, -10000);
        assertEquals(-Math.PI / 2, camera.pitch());
    }

    @Test
    void zoomSupportsBothSystemAndSurfaceInspectionWithoutInfinity() {
        assertEquals(1, ChartOrbitCamera.clampZoom(Double.NaN));
        assertEquals(0.05, ChartOrbitCamera.clampZoom(0));
        assertEquals(1_000_000, ChartOrbitCamera.clampZoom(1e12));
        assertEquals(1000, ChartOrbitCamera.clampZoom(1000));
    }
}
