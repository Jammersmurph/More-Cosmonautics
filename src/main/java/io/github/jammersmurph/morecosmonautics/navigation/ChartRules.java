package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.OptionalInt;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;

public final class ChartRules {
    public static final int COORDINATE_LIMIT = 29_999_984;
    public static final int MAX_PLANETS = 1024;

    private ChartRules() {}

    public static boolean isHologramTable(String blockId) {
        // The display name and Java class say "Table"; the registered ID does not.
        return "rocketnautics:hologram_block".equals(blockId);
    }

    public static OptionalInt coordinate(String text) {
        try {
            int value = Integer.parseInt(text);
            return Math.abs((long) value) <= COORDINATE_LIMIT ? OptionalInt.of(value) : OptionalInt.empty();
        } catch (NumberFormatException ignored) {
            return OptionalInt.empty();
        }
    }

    public static UUID pointId(String dimension, int x, int y, int z) {
        return UUID.nameUUIDFromBytes(("morecosmonautics:chart/" + dimension + "/" + x + "/" + y + "/" + z)
                .getBytes(StandardCharsets.UTF_8));
    }

    public static BlockPos arrival(int x, int z, int serverHeight) {
        if (Math.abs((long) x) > COORDINATE_LIMIT || Math.abs((long) z) > COORDINATE_LIMIT
                || serverHeight < 1 || serverHeight > 2031) {
            throw new IllegalArgumentException("Invalid chart coordinates");
        }
        return new BlockPos(x, serverHeight, z);
    }
}
