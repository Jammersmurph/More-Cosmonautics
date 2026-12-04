package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridge;
import java.lang.reflect.Method;

/** Client-only access to the native synchronized position for the existing hologram velocity arrow. */
public final class CruiseView {
    private static Method received;
    private static Method normSquared;
    private static boolean failed;
    private CruiseView() {}

    public static Object velocity(Object nativeVelocity, Object date, Object frame) {
        if (failed || date == null || frame == null) return nativeVelocity;
        try {
            if (received == null) received = Class.forName("dev.devce.rocketnautics.client.DeepSpaceHandler")
                    .getMethod("getReceivedPosition");
            return CruiseBridge.navigationVelocity(received.invoke(null), date, frame, nativeVelocity);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            MoreCosmonautics.LOGGER.warn("Compressed navigation velocity view unavailable; retaining native arrow", error);
            return nativeVelocity;
        }
    }

    /** Native arrow rendering normalizes its input; a stationary ship has no heading. */
    public static boolean hasHeading(Object velocity) {
        if (velocity == null) return false;
        try {
            if (normSquared == null) normSquared = velocity.getClass().getMethod("getNormSq");
            double squared = (double) normSquared.invoke(velocity);
            return Double.isFinite(squared) && squared > 1e-18;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            return false;
        }
    }
}
