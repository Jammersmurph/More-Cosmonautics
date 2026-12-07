package io.github.jammersmurph.morecosmonautics.movement;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Engine-only part of one accepted native force total; RCS/drag and all torque remain in the native remainder. */
public final class EngineOrbitLedger {
    public interface Access { EngineOrbitLedger morecosmonautics$orbitEngines(); }
    public record Pending(Object ship, BlockEntity engine, Vector3d impulse) {}
    private Object ship;
    private BlockEntity engine;
    private boolean conflict;
    private final Vector3d impulse = new Vector3d();

    public void add(Object ship, BlockEntity engine, Vector3dc value) {
        if (conflict || ship == null || !new Vector3d(value).isFinite()) { conflict = true; return; }
        if (this.ship != null && this.ship != ship) { conflict = true; return; }
        this.ship = ship;
        this.engine = engine;
        impulse.add(value);
    }

    public Pending take() {
        Pending result = conflict || ship == null || !impulse.isFinite()
                ? null : new Pending(ship, engine, new Vector3d(impulse));
        clear();
        return result;
    }

    public void clear() { ship = null; engine = null; conflict = false; impulse.zero(); }
}
