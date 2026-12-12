package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.warp.WarpDepartureRules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Map;
import java.util.WeakHashMap;

/** Server-side interop, without packaging or requiring CosmoWarp's implementation. */
public final class WarpDriveGate {
    private static final Map<BlockEntity, Long> NOTIFIED = new WeakHashMap<>();

    private WarpDriveGate() {}

    public static boolean blocked(BlockEntity drive) {
        return drive.getLevel() instanceof ServerLevel level
                && !WarpDepartureRules.canDepart(level.dimension().location().toString());
    }

    public static boolean inSpace(BlockEntity drive) {
        return drive.getLevel() != null && WarpDepartureRules.canDepart(
                drive.getLevel().dimension().location().toString());
    }

    public static void explain(BlockEntity drive) {
        if (!(drive.getLevel() instanceof ServerLevel level)) {
            return;
        }
        long time = level.getGameTime();
        Long previous = NOTIFIED.get(drive);
        if (previous != null && time >= previous && time - previous < 40) {
            return;
        }
        NOTIFIED.put(drive, time);
        MoreCosmonautics.LOGGER.info("Warp denied outside deep space: {} at {}",
                level.dimension().location(), drive.getBlockPos());
        // The upstream menu exposes its drive publicly. Notify the actual user
        // rather than searching world coordinates (ship blocks live in plots).
        for (var player : level.players()) {
            try {
                var field = player.containerMenu.getClass().getField("blockEntity");
                if (field.get(player.containerMenu) == drive) {
                    player.displayClientMessage(Component.translatable(
                            "message.morecosmonautics.warp.requires_space"), false);
                }
            } catch (NoSuchFieldException | IllegalAccessException ignored) {
                // Other menus do not belong to this drive.
            }
        }
    }

    public static Object rejectedResult() {
        return Result.VALUE;
    }

    public static Object rejectedHyperJump() {
        return HyperResult.VALUE;
    }

    public static Object rejectedCreativeWarp() {
        return CreativeResult.VALUE;
    }

    public static void clear() {
        NOTIFIED.clear();
    }

    private static final class Result {
        // CosmoWarp 1.1.0's NOT_SERVER is its generic "Warp failed" GUI result.
        // Resolve lazily so this optional mod is never loaded when absent.
        private static final Object VALUE = resolveResult("WarpDriveBlockEntity$WarpResult", "NOT_SERVER");
    }

    private static final class HyperResult {
        private static final Object VALUE = resolveResult("HyperDriveBlockEntity$JumpResult", "INVALID_DESTINATION");
    }

    private static final class CreativeResult {
        private static final Object VALUE = resolveResult("CreativeDriveBlockEntity$GoResult", "INVALID_DESTINATION");
    }

    private static Object resolveResult(String resultType, String constant) {
        try {
            return Class.forName("dev.waco0311.cosmowarp.block.entity." + resultType)
                    .getField(constant).get(null);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Unsupported CosmoWarp result API: " + resultType, error);
        }
    }
}
