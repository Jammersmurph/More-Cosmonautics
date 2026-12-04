package io.github.jammersmurph.morecosmonautics.movement;

import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** One native force total's accepted engine contribution; cleared on application or reset. */
public final class EngineImpulseBatch {
    public record Pending(Object ship, BlockEntity engine, Vector3d impulse) {}
    private Object ship;
    private BlockEntity engine;
    private final Vector3d impulse = new Vector3d();

    public void add(Object ship, BlockEntity engine, Vector3dc value) {
        if (this.ship != null && this.ship != ship) {
            throw new IllegalArgumentException("A force total cannot belong to two ships");
        }
        this.ship = ship;
        this.engine = engine;
        impulse.add(value);
    }

    public Pending take() {
        Pending result = ship == null ? null : new Pending(ship, engine, new Vector3d(impulse));
        clear();
        return result;
    }

    public void clear() { ship = null; engine = null; impulse.zero(); }
}
