package io.github.jammersmurph.morecosmonautics.network;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Planet identity only: no client-supplied universe position, path, or arrival Y. */
public record ChartRoutePayload(int containerId, Optional<ResourceLocation> destination)
        implements CustomPacketPayload {
    public static final Type<ChartRoutePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MoreCosmonautics.MOD_ID, "chart_route"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChartRoutePayload> CODEC =
            StreamCodec.of((buffer, value) -> {
                buffer.writeVarInt(value.containerId);
                buffer.writeBoolean(value.destination.isPresent());
                value.destination.ifPresent(buffer::writeResourceLocation);
            }, buffer -> new ChartRoutePayload(buffer.readVarInt(),
                    buffer.readBoolean() ? Optional.of(buffer.readResourceLocation()) : Optional.empty()));

    @Override public Type<ChartRoutePayload> type() { return TYPE; }
}
