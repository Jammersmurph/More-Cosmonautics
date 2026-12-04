package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Namespaced persistent table data, carried by Create's existing save/update packets. */
public final class ChartRoute {
    public static final String KEY = "morecosmonautics:chart_route";

    private ChartRoute() {}

    public static Optional<ResourceLocation> read(CompoundTag data) {
        if (!data.contains(KEY, Tag.TAG_STRING) || data.getString(KEY).isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(ResourceLocation.tryParse(data.getString(KEY)));
    }

    public static Optional<ResourceLocation> read(BlockEntity table) {
        return read(table.getPersistentData());
    }

    public static void write(CompoundTag data, Optional<ResourceLocation> destination) {
        if (destination.isPresent()) {
            data.putString(KEY, destination.get().toString());
        } else {
            data.remove(KEY);
        }
    }
}
