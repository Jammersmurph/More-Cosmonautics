package io.github.jammersmurph.morecosmonautics.navigation;

import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/** Per-player planet identity only. Never a ship course or a client-supplied position. */
public final class PersonalPlanetTarget {
    public static final String KEY = "morecosmonautics:helmet_planet";
    private PersonalPlanetTarget() {}

    public static Optional<ResourceLocation> read(CompoundTag data) {
        if (!data.contains(KEY, Tag.TAG_STRING)) return Optional.empty();
        String id = data.getString(KEY);
        return id.length() <= 256 ? Optional.ofNullable(ResourceLocation.tryParse(id)) : Optional.empty();
    }

    public static void write(CompoundTag data, Optional<ResourceLocation> target) {
        if (target.isPresent()) data.putString(KEY, target.get().toString());
        else data.remove(KEY);
    }
}
