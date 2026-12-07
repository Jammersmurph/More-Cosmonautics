package io.github.jammersmurph.morecosmonautics.client;

import java.lang.reflect.Method;

/** Client-only access to the native synchronized position for the existing hologram velocity arrow. */
public final class CruiseView {
    private static Method normSquared;
    private CruiseView() {}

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
