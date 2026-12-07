package io.github.jammersmurph.morecosmonautics.movement;

import java.util.UUID;
import net.minecraft.core.Direction;

/** Faces are in the ship's block frame, not world axes; a rolled ship still has local-UP floors. */
public final class FloorBootsRules {
    private FloorBootsRules() {}

    public static boolean grips(UUID gravityShip, UUID surfaceShip, Direction face) {
        return gravityShip != null && gravityShip.equals(surfaceShip) && face == Direction.UP;
    }
}
