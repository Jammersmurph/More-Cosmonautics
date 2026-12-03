package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.warp.KineticRelocation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.Method;

/** Public Sable API only; no chunk creation or access to removed plot contents. */
public final class KineticPlotRecovery {
    private static Api api;
    private static boolean failed;

    private KineticPlotRecovery() {}

    public static boolean needsRecovery(BlockEntity entity, BlockPos source, Long network) {
        if (!(entity.getLevel() instanceof ServerLevel level) || failed
                || (source == null && network == null)) {
            return false;
        }
        try {
            if (api == null) {
                Class<?> container = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
                api = new Api(container.getMethod("getContainer", Level.class),
                        container.getMethod("getPlot", ChunkPos.class),
                        container.getMethod("inBounds", BlockPos.class));
            }
            Object container = api.container.invoke(null, level);
            if (container == null || api.plot.invoke(container, new ChunkPos(entity.getBlockPos())) == null) {
                return false;
            }
            return abandoned(container, source)
                    || (network != null && abandoned(container, BlockPos.of(network)));
        } catch (ReflectiveOperationException | LinkageError error) {
            failed = true;
            MoreCosmonautics.LOGGER.error("Cannot check saved kinetic plot references", error);
            return false;
        }
    }

    private static boolean abandoned(Object container, BlockPos reference) throws ReflectiveOperationException {
        if (reference == null) {
            return false;
        }
        boolean reserved = (boolean) api.inBounds.invoke(container, reference);
        return KineticRelocation.abandonedPlotReference(true, reserved,
                !reserved || api.plot.invoke(container, new ChunkPos(reference)) != null);
    }

    public static void reactivateGenerator(BlockEntity entity) {
        try {
            // Public Create generator flag. Ordinary kinetics do not have this field.
            entity.getClass().getField("reActivateSource").setBoolean(entity, true);
        } catch (NoSuchFieldException ignored) {
            // Not a generator.
        } catch (IllegalAccessException error) {
            throw new IllegalStateException("Cannot restart relocated kinetic generator", error);
        }
    }

    private record Api(Method container, Method plot, Method inBounds) {}
}
