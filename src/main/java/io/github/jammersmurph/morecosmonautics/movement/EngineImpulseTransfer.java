package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;

/** Moves a measured engine delta between local/orbital ledgers, never manufacturing momentum. */
public final class EngineImpulseTransfer {
    private EngineImpulseTransfer() {}

    @FunctionalInterface
    public interface Change { void apply(Vector delta) throws ReflectiveOperationException; }

    public static boolean commit(Vector before, Vector after, Change local, Change orbital)
            throws ReflectiveOperationException {
        Vector delivered = after.subtract(before);
        if (!before.finite() || !after.finite() || !delivered.finite() || delivered.length() <= 1e-10) return false;
        // Remove translation only. The native at-point angular impulse is untouched.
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
