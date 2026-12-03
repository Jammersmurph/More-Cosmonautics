package io.github.jammersmurph.morecosmonautics.network;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

/** Entity ID is ignored from client senders and filled in by the server. */
public record ViewFramePayload(int entityId, float x, float y, float z, float w) implements CustomPacketPayload {
    public static final Type<ViewFramePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MoreCosmonautics.MOD_ID, "view_frame"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ViewFramePayload> CODEC =
            StreamCodec.of((buffer, value) -> {
                buffer.writeVarInt(value.entityId);
                buffer.writeFloat(value.x);
                buffer.writeFloat(value.y);
                buffer.writeFloat(value.z);
                buffer.writeFloat(value.w);
            }, buffer -> new ViewFramePayload(buffer.readVarInt(), buffer.readFloat(),
                    buffer.readFloat(), buffer.readFloat(), buffer.readFloat()));

    public static ViewFramePayload of(int id, Quaternionf frame) {
        return new ViewFramePayload(id, frame.x, frame.y, frame.z, frame.w);
    }

    public Quaternionf orientation() {
        return new Quaternionf(x, y, z, w);
    }

    @Override
    public Type<ViewFramePayload> type() {
        return TYPE;
    }
}
