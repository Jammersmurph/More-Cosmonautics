package io.github.jammersmurph.morecosmonautics.movement;

import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CruiseStateTest {
    @Test
    void optionalPacketTrailerRoundTripsWithoutChangingNativePrefix() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeInt(123456);
            var sender = enabled();
            sender.courseTarget = "test:destination";
            sender.courseConflict = true;
            sender.offCourseSpeedLimit = 100;
            sender.heightLimit = OrbitalHeightBand.DEFAULT_LIMIT;
            sender.write(buffer);
            assertEquals(123456, buffer.readInt());
            var receiver = new CruiseState();
            Object universe = new Object();
            receiver.read(buffer, universe);
            assertEquals("Vesper", receiver.anchor);
            assertEquals(1000, receiver.factor);
            assertTrue(receiver.enabled);
            assertSame(universe, receiver.universe);
            assertEquals(0, buffer.readableBytes());
            assertEquals(sender.courseTarget, receiver.courseTarget);
            assertTrue(receiver.courseConflict);
            assertEquals(100, receiver.offCourseSpeedLimit);
            assertEquals(sender.heightLimit, receiver.heightLimit);
            assertFalse(receiver.serverOwned);
        } finally { buffer.release(); }
    }

    @Test
    void nativeOrUnrelatedTrailersAreNotConsumedAndDoNotEnableMapping() {
        for (int count : new int[]{0, 2, 8}) {
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                buffer.writeZero(count);
                var receiver = enabled();
                receiver.read(buffer, new Object());
                assertEquals(0, buffer.readerIndex());
                assertFalse(receiver.enabled);
                assertEquals(1, receiver.factor);
            } finally { buffer.release(); }
        }
    }

    @Test
    void unsupportedMetadataVersionCannotEnableCompressionWithoutCourseSafetyData() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeInt(0x4d434d31);
            buffer.writeVarInt(1); // Old metadata had no ship-course consensus.
            buffer.writeUtf("Vesper", 256);
            buffer.writeVarInt(1000);
            var receiver = enabled();
            receiver.read(buffer, new Object());
            assertFalse(receiver.enabled);
            assertEquals("", receiver.courseTarget);
            assertEquals(0, buffer.readerIndex());
        } finally { buffer.release(); }
    }

    @Test
    void everyTruncatedTrailerFallsBackWithoutPartialAnchorOrReaderConsumption() {
        var full = new FriendlyByteBuf(Unpooled.buffer());
        try {
            enabled().write(full);
            for (int length = 0; length < full.readableBytes(); length++) {
                var truncated = new FriendlyByteBuf(full.copy(0, length));
                try {
                    var receiver = new CruiseState();
                    receiver.read(truncated, new Object());
                    assertFalse(receiver.enabled, "length=" + length);
                    assertEquals("", receiver.anchor);
                    assertEquals(0, truncated.readerIndex());
                } finally { truncated.release(); }
            }
        } finally { full.release(); }
    }

    @Test
    void predictionsCopyAnchorAndFactorAndSavedDataOnlyAddsNamespacedMetadata() {
        var source = enabled();
        source.universe = new Object();
        source.lastOrbitalImpulse = new CruiseMetric.Vector(1, -2, 3);
        source.lastOrbitalImpulseTicks = 123;
        source.impulseBaselineOrbit = new Object();
        source.courseTarget = "test:destination";
        source.courseConflict = true;
        source.shipCourses.put("ship-a", "test:destination");
        source.shipCourses.put("ship-b", "");
        source.ragdollBodies.add("ragdoll-arm");
        source.completedCourses.put("unloaded-ship", "test:destination");
        source.offCourseSpeedLimit = 100;
        source.heightLimit = OrbitalHeightBand.DEFAULT_LIMIT;
        source.heightSampled = true;
        source.serverOwned = true;
        source.loadedShips = 2;
        var prediction = new CruiseState();
        source.copyTo(prediction);
        assertEquals(source.anchor, prediction.anchor);
        assertEquals(source.factor, prediction.factor);
        assertSame(source.universe, prediction.universe);
        assertTrue(prediction.enabled);
        assertEquals(CruiseMetric.Vector.ZERO, prediction.lastOrbitalImpulse);
        assertEquals(Long.MIN_VALUE, prediction.lastOrbitalImpulseTicks);
        assertNull(prediction.impulseBaselineOrbit);
        assertEquals(source.courseTarget, prediction.courseTarget);
        assertTrue(prediction.courseConflict);
        assertTrue(prediction.shipCourses.isEmpty()); // Client predictions need consensus, not ownership.
        assertTrue(prediction.ragdollBodies.isEmpty());
        assertTrue(prediction.completedCourses.isEmpty());
        assertEquals(100, prediction.offCourseSpeedLimit);
        assertEquals(source.heightLimit, prediction.heightLimit);
        assertFalse(prediction.heightSampled);
        assertFalse(prediction.serverOwned);
        assertEquals(0, prediction.loadedShips);
        var data = new CompoundTag();
        data.putLong("LocalTicks", 456);
        data.putString("Frame", "sol");
        source.save(data);
        var loaded = new CruiseState();
        loaded.load(data);
        assertEquals("Vesper", loaded.anchor);
        assertEquals(source.shipCourses, loaded.shipCourses);
        assertEquals(source.ragdollBodies, loaded.ragdollBodies);
        assertEquals(source.completedCourses, loaded.completedCourses);
        assertEquals(456, data.getLong("LocalTicks"));
        assertEquals("sol", data.getString("Frame"));
        loaded.reset();
        assertFalse(loaded.enabled);
        assertEquals("", loaded.anchor);
    }

    private static CruiseState enabled() {
        var state = new CruiseState();
        state.anchor = "Vesper";
        state.factor = 1000;
        state.enabled = true;
        return state;
    }
}
