package io.github.jammersmurph.morecosmonautics.warp;

import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import org.joml.Vector3d;

/** Execution-time CosmoWarp height override; saved points and the original vector stay untouched. */
public final class WarpArrival {
    private WarpArrival() {}

    public static Vector3d destination(Vector3d nativeDestination) {
        return atHeight(nativeDestination, NavigationSettings.CHART_ARRIVAL_HEIGHT.get());
    }

    public static Vector3d atHeight(Vector3d nativeDestination, int height) {
        return new Vector3d(nativeDestination.x, height, nativeDestination.z);
    }
}
