package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.network.ChartRoutePayload;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChartRouteTest {
    @Test
    void storesOnlyTheSelectedDimensionWithoutTouchingNativeTableOrWarpData() {
        var data = new CompoundTag();
        data.putInt("ScrollValue1", 4);
        data.putInt("ScrollValue2", 25);
        data.putString("unrelated", "preserve");
        var original = data.copy();
        var destination = ResourceLocation.parse("morecosmonautics_worlds:venus");
        ChartRoute.write(data, Optional.of(destination));
        assertEquals(Optional.of(destination), ChartRoute.read(data));
        assertEquals(4, data.getInt("ScrollValue1"));
        assertEquals(25, data.getInt("ScrollValue2"));
        ChartRoute.write(data, Optional.empty());
        assertEquals(original, data);
        assertTrue(ChartRoute.read(data).isEmpty());
    }

    @Test
    void missingBlankMalformedAndWrongTypeTagsDoNotSelectAFakePlanet() {
        var data = new CompoundTag();
        assertTrue(ChartRoute.read(data).isEmpty());
        for (String value : new String[]{"", " ", "INVALID planet", "a:b:c"}) {
            data.putString(ChartRoute.KEY, value);
            assertTrue(ChartRoute.read(data).isEmpty(), value);
        }
        data.putInt(ChartRoute.KEY, 123);
        assertTrue(ChartRoute.read(data).isEmpty());
    }

    @Test
    void selectionSurvivesDiskNbtRoundTrip() throws Exception {
        var data = new CompoundTag();
        var destination = ResourceLocation.parse("minecraft:overworld");
        ChartRoute.write(data, Optional.of(destination));
        var bytes = new java.io.ByteArrayOutputStream();
        NbtIo.writeCompressed(data, bytes);
        var loaded = NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes.toByteArray()),
                NbtAccounter.unlimitedHeap());
        assertEquals(Optional.of(destination), ChartRoute.read(loaded));
    }

    @Test
    void routePacketsContainOnlyMenuAndOptionalDimensionAndRoundTripForPlotAndClear() {
        for (var destination : java.util.List.of(Optional.of(ResourceLocation.parse("rocketnautics:moon")),
                Optional.<ResourceLocation>empty())) {
            var expected = new ChartRoutePayload(7, destination);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                ChartRoutePayload.CODEC.encode(buffer, expected);
                assertEquals(expected, ChartRoutePayload.CODEC.decode(buffer));
                assertEquals(0, buffer.readableBytes());
            } finally {
                buffer.release();
            }
        }
    }
}
