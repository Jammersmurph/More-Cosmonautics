package io.github.jammersmurph.morecosmonautics.network;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** S2C to the owning player only; no client-authoritative HUD selection. */
public record HelmetTargetSyncPayload(Optional<ResourceLocation> planet, boolean coursePlotted) implements CustomPacketPayload {
    public HelmetTargetSyncPayload(Optional<ResourceLocation> planet) { this(planet, false); }
    public static final Type<HelmetTargetSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(MoreCosmonautics.MOD_ID, "helmet_target_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HelmetTargetSyncPayload> CODEC = StreamCodec.of(
            (buffer, value) -> {
                buffer.writeBoolean(value.planet().isPresent());
                value.planet().ifPresent(buffer::writeResourceLocation);
                buffer.writeBoolean(value.coursePlotted());
            }, buffer -> new HelmetTargetSyncPayload(
                    buffer.readBoolean() ? Optional.of(buffer.readResourceLocation()) : Optional.empty(),
                    buffer.readBoolean()));
    @Override public Type<HelmetTargetSyncPayload> type() { return TYPE; }
}
