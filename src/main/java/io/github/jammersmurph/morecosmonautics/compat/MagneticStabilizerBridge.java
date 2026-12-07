package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import java.lang.reflect.Method;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Optional public Sable handle API; no compile/runtime dependency on local modpack JARs. */
public final class MagneticStabilizerBridge {
    private static boolean warned;
    private static final ClassValue<Api> HANDLES = new ClassValue<>() {
        @Override protected Api computeValue(Class<?> type) {
            try {
                return new Api(type.getMethod("isValid"), type.getMethod("getAngularVelocity", Vector3d.class),
                        type.getMethod("addLinearAndAngularVelocity", Vector3dc.class, Vector3dc.class));
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Cannot resolve magnetic stabilizer handle", error);
            }
        }
    };

    private MagneticStabilizerBridge() {}

    /** The caller retains native power/mass gates. Cancel current spin only; never touch translation or pose. */
    public static boolean haltRotation(Object handle) {
        if (handle == null) return false;
        try {
            Api api = HANDLES.get(handle.getClass());
            if (!(boolean) api.valid.invoke(handle)) return false;
            Vector3d angular = new Vector3d((Vector3dc) api.angular.invoke(handle, new Vector3d()));
            if (!angular.isFinite()) return false;
            api.addVelocity.invoke(handle, new Vector3d(), angular.negate());
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            if (!warned) MoreCosmonautics.LOGGER.warn(
                    "Immediate magnetic stabilization unavailable; retaining native damping", error);
            warned = true;
            return false;
        }
    }

    private record Api(Method valid, Method angular, Method addVelocity) {}
}
