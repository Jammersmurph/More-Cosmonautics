package io.github.jammersmurph.morecosmonautics.navigation;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record PlanetOption(ResourceLocation dimension, String name, int transitionHeight) {
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeResourceLocation(dimension);
        buffer.writeUtf(name, 256);
        buffer.writeVarInt(transitionHeight);
    }

    public static PlanetOption read(RegistryFriendlyByteBuf buffer) {
        return new PlanetOption(buffer.readResourceLocation(), buffer.readUtf(256), buffer.readVarInt());
    }
}
