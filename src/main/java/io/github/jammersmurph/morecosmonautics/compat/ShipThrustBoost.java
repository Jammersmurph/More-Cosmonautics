package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.ShipThrustRules;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import java.lang.reflect.Field;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Narrow optional-engine bridges; no Sable/Propulsion classes on our core loading path. */
public final class ShipThrustBoost {
    private static final ClassValue<Owner> OWNERS = new ClassValue<>() {
        @Override protected Owner computeValue(Class<?> type) {
            try {
                // Create's public BlockEntityBehaviour API, inherited by Cosmonautics ThrustBehaviour.
                return new Owner(type.getField("blockEntity"));
            } catch (ReflectiveOperationException error) {
                MoreCosmonautics.LOGGER.warn("Ship thrust boost cannot resolve engine owner for {}; retaining native thrust",
                        type.getName(), error);
                return new Owner(null);
            }
        }
    };

    private ShipThrustBoost() {}

    public static Vector3dc fromBehaviour(Vector3dc impulse, Object behaviour) {
        return scale(impulse, owner(behaviour));
    }

    public static BlockEntity owner(Object behaviour) { return OWNERS.get(behaviour.getClass()).read(behaviour); }

    public static Vector3dc scale(Vector3dc impulse, BlockEntity engine) {
        if (engine == null || engine.getLevel() == null) return impulse;
        var level = engine.getLevel();
        // Avoid consulting the server config at all on a client/outside the one allowed dimension.
        if (level.isClientSide() || !SpaceRules.isDeepSpace(level.dimension().location().toString())) return impulse;
        var block = BuiltInRegistries.BLOCK.getKey(engine.getBlockState().getBlock());
        boolean rcs = ShipThrustRules.isRcs(block.getPath());
        if (rcs) return impulse; // Do not make fine attitude controls 100x more twitchy.
        double factor = ShipThrustRules.multiplier(level.dimension().location().toString(), true,
                false, NavigationSettings.SPACE_SHIP_THRUST_MULTIPLIER.get());
        return ShipThrustRules.scale(impulse, factor);
    }

    public static Vector3d scaleMutable(Vector3d impulse, BlockEntity engine) {
        Vector3dc result = scale(impulse, engine);
        return result == impulse ? impulse : new Vector3d(result);
    }

    private static final class Owner {
        private final Field field;
        private boolean failed;
        private Owner(Field field) { this.field = field; }
        private BlockEntity read(Object behaviour) {
            if (field == null || failed) return null;
            try {
                return (BlockEntity) field.get(behaviour);
            } catch (ReflectiveOperationException | ClassCastException error) {
                failed = true;
                MoreCosmonautics.LOGGER.warn("Ship thrust boost owner lookup failed; retaining native thrust", error);
                return null;
            }
        }
    }
}
