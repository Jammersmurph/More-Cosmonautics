package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import java.lang.reflect.Method;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/** Optional public API adapter. No upstream classes on the addon's loading path. */
public final class RagdollCompat {
    private static Api api;
    private static boolean warned;
    private static final Map<Object, Classification> CLASSIFICATIONS = new WeakHashMap<>();
    private RagdollCompat() {}

    public static void initialize() {
        if (!ModList.get().isLoaded("sable_player_ragdoll")) return;
        try {
            api = resolve();
            MoreCosmonautics.LOGGER.info("Sable Ragdolls gravity/navigation compatibility enabled");
        } catch (ReflectiveOperationException | LinkageError error) { warn(error); }
    }

    private static Api resolve() throws ReflectiveOperationException {
        ClassLoader loader = RagdollCompat.class.getClassLoader();
        Class<?> sublevel = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel", false, loader);
        Class<?> ownership = Class.forName("dev.leo.sableplayerragdoll.physics.RagdollBlockOwnership", false, loader);
        Class<?> block = Class.forName("dev.leo.sableplayerragdoll.physics.RagdollOwnedBlock", false, loader);
        Method identity = block.getMethod("ragdollIdentity");
        // Exact lookups must not enumerate unrelated client-facing methods on a dedicated server.
        return new Api(MethodHandles.publicLookup().findStatic(ownership, "blocks",
                        MethodType.methodType(java.util.List.class, sublevel)), identity,
                identity.getReturnType().getMethod("limb"), sublevel.getMethod("getLevel"), sublevel.getMethod("getUniqueId"));
    }

    public static boolean isRagdoll(Object sublevel) {
        if (api == null || sublevel == null) return false;
        try {
            Object level = api.level.invoke(sublevel);
            if (level instanceof Level world && world.isClientSide()) return false;
            long tick = level instanceof Level world ? world.getGameTime() : 0;
            Classification cached = CLASSIFICATIONS.get(sublevel);
            if (cached != null && cached.level == level && cached.tick == tick) return cached.ragdoll;
            Object bodyId = api.id.invoke(sublevel);
            boolean ragdoll = false;
            // Inspect this body only, not every loaded limb for every ship/physics substep.
            // Identity survives severing; detached limbs must still feel compartment gravity.
            for (Object block : (Iterable<?>) api.blocks.invokeWithArguments(sublevel)) {
                if (bodyId.equals(api.limb.invoke(api.identity.invoke(block)))) {
                    ragdoll = true;
                    break;
                }
            }
            CLASSIFICATIONS.put(sublevel, new Classification(level, tick, ragdoll));
            return ragdoll;
        } catch (Throwable error) {
            if (error instanceof Error fatal && !(fatal instanceof LinkageError)) throw fatal;
            warn(error);
            return false;
        }
    }

    public static void clear() { CLASSIFICATIONS.clear(); }

    /** The native seat is also synchronized client-side; no server registry/client cache access. */
    public static boolean isSeated(Player player) {
        var vehicle = player.getVehicle();
        return vehicle != null && vehicle.getType().builtInRegistryHolder().key().location().getNamespace()
                .equals("sable_player_ragdoll");
    }

    private static void warn(Throwable error) {
        if (!warned) MoreCosmonautics.LOGGER.warn("Sable Ragdolls compatibility unavailable; retaining native behavior", error);
        warned = true;
    }

    private record Api(MethodHandle blocks, Method identity, Method limb, Method level, Method id) {}
    private record Classification(Object level, long tick, boolean ragdoll) {}
}
