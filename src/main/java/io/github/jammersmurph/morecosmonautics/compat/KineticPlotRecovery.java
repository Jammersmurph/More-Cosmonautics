package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.warp.KineticRelocation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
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
            if (api == null) api = resolve();
            Object container = api.containerHolder.invoke(level);
            if (container == null || api.plot.invoke(container, new ChunkPos(entity.getBlockPos())) == null) {
                return false;
            }
            return abandoned(container, source)
                    || (network != null && abandoned(container, BlockPos.of(network)));
        } catch (Throwable error) {
            if (failed) return false;
            failed = true;
            MoreCosmonautics.LOGGER.error("Cannot check saved kinetic plot references", error);
            return false;
        }
    }

    private static Api resolve() throws Throwable {
        // SubLevelContainer has getContainer(ClientLevel), which dist-cleaner rejects on dedicated servers.
        // Reach the container through the common holder interface and resolve methods defensively.
        Class<?> holder = Class.forName("dev.ryanhcode.sable.mixinterface.plot.SubLevelContainerHolder");
        MethodHandle containerHolder = MethodHandles.publicLookup().unreflect(holder.getMethod("sable$getPlotContainer"));
        Class<?> container = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
        return new Api(containerHolder, safeHandle(container, "getPlot", ChunkPos.class),
                safeHandle(container, "inBounds", BlockPos.class));
    }

    private static MethodHandle safeHandle(Class<?> owner, String name, Class<?>... params) throws Throwable {
        try {
            Method m = owner.getDeclaredMethod(name, params);
            return MethodHandles.publicLookup().unreflect(m);
        } catch (Throwable ignored) {
            // Dist cleaner can poison overload introspection on SubLevelContainer.
        }
        try {
            Method m = owner.getMethod(name, params);
            return MethodHandles.publicLookup().unreflect(m);
        } catch (Throwable ignored) {
            // Fall through.
        }
        for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Method m : c.getDeclaredMethods()) {
                    if (m.getName().equals(name) && m.getParameterCount() == params.length && sameParams(m, params)) {
                        return MethodHandles.publicLookup().unreflect(m);
                    }
                }
            } catch (Throwable ignored) {
                // Skip classes whose signatures cannot be inspected on this distribution.
            }
        }
        throw new NoSuchMethodException(owner.getName() + '#' + name);
    }

    private static boolean sameParams(Method method, Class<?>[] params) {
        try {
            Class<?>[] actual = method.getParameterTypes();
            for (int i = 0; i < params.length; i++) if (actual[i] != params[i]) return false;
            return true;
        } catch (Throwable error) {
            return false;
        }
    }

    private static boolean abandoned(Object container, BlockPos reference) throws Throwable {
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

    private record Api(MethodHandle containerHolder, MethodHandle plot, MethodHandle inBounds) {}
}
