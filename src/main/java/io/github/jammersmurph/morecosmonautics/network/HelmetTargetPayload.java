package io.github.jammersmurph.morecosmonautics.network;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** C2S chart action: the server validates this planet against its live catalog. */
public record HelmetTargetPayload(int containerId, Optional<ResourceLocation> planet) implements CustomPacketPayload {
    public static final Type<HelmetTargetPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MoreCosmonautics.MOD_ID, "helmet_target"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HelmetTargetPayload> CODEC = StreamCodec.of(
            (buffer, value) -> {
                buffer.writeVarInt(value.containerId());
                buffer.writeBoolean(value.planet().isPresent());
                value.planet().ifPresent(buffer::writeResourceLocation);
            }, buffer -> new HelmetTargetPayload(buffer.readVarInt(),
                    buffer.readBoolean() ? Optional.of(buffer.readResourceLocation()) : Optional.empty()));
    @Override public Type<HelmetTargetPayload> type() { return TYPE; }
}
