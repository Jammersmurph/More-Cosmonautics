package io.github.jammersmurph.morecosmonautics.network;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** No client-supplied height: the server reads its own config when writing. */
public record ChartDestinationPayload(int containerId, ResourceLocation dimension, int x, int z)
        implements CustomPacketPayload {
    public static final Type<ChartDestinationPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MoreCosmonautics.MOD_ID, "chart_destination"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ChartDestinationPayload> CODEC =
            StreamCodec.of((buffer, value) -> {
                buffer.writeVarInt(value.containerId);
                buffer.writeResourceLocation(value.dimension);
                buffer.writeInt(value.x);
                buffer.writeInt(value.z);
            }, buffer -> new ChartDestinationPayload(buffer.readVarInt(), buffer.readResourceLocation(),
                    buffer.readInt(), buffer.readInt()));

    @Override public Type<ChartDestinationPayload> type() { return TYPE; }
}
