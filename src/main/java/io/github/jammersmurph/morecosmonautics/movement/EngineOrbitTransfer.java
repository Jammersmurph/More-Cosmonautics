package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.navigation.NavigationMath.Vector;

/** Transfer measured, accepted translation once; never scale an engine's requested impulse. */
public final class EngineOrbitTransfer {
    private EngineOrbitTransfer() {}

    @FunctionalInterface
    public interface Change { void apply(Vector delta) throws ReflectiveOperationException; }

    public static boolean commit(Vector before, Vector after, Change local, Change orbital)
            throws ReflectiveOperationException {
        Vector delivered = after.subtract(before);
        if (!before.finite() || !after.finite() || !delivered.finite() || delivered.length() <= 1e-10) return false;
        local.apply(delivered.multiply(-1));
        try {
            orbital.apply(delivered);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            try { local.apply(delivered); }
            catch (ReflectiveOperationException | RuntimeException | LinkageError rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
        return true;
    }
}
