package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.network.HelmetTargetPayload;
import io.github.jammersmurph.morecosmonautics.network.HelmetTargetSyncPayload;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HelmetTargetPayloadTest {
    @Test
    void onlyServerSyncCarriesTheSuccessfulPlotAcknowledgement() {
        assertEquals(List.of("containerId", "planet"),
                java.util.Arrays.stream(HelmetTargetPayload.class.getRecordComponents()).map(c -> c.getName()).toList());
        assertEquals(List.of("planet", "coursePlotted"),
                java.util.Arrays.stream(HelmetTargetSyncPayload.class.getRecordComponents()).map(c -> c.getName()).toList());
        for (var target : List.of(Optional.of(ResourceLocation.parse("minecraft:overworld")),
                Optional.<ResourceLocation>empty())) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                var request = new HelmetTargetPayload(7, target);
                HelmetTargetPayload.CODEC.encode(buffer, request);
                assertEquals(request, HelmetTargetPayload.CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
                buffer.clear();
                var plotted = new HelmetTargetSyncPayload(target, true);
                HelmetTargetSyncPayload.CODEC.encode(buffer, plotted);
                assertEquals(plotted, HelmetTargetSyncPayload.CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
                assertFalse(new HelmetTargetSyncPayload(target).coursePlotted());
                buffer.clear();
                var sync = new HelmetTargetSyncPayload(target);
                HelmetTargetSyncPayload.CODEC.encode(buffer, sync);
                assertEquals(sync, HelmetTargetSyncPayload.CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally { buffer.release(); }
        }
    }
}
