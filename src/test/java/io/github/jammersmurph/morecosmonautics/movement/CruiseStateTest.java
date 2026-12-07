package io.github.jammersmurph.morecosmonautics.movement;

import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CruiseStateTest {
    private CruiseState sample() {
        var state = new CruiseState();
        state.anchor = "Earth";
        state.courseTarget = "test:moon";
        state.courseConflict = true;
        state.shipCourses.put("ship", "test:moon");
        state.completedCourses.put("unloaded", "test:moon");
        state.ragdollBodies.add("limb");
        return state;
    }

    @Test
    void navigationTrailerPreservesNativePrefixAndRoundTrips() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeLong(123456789);
            sample().write(buffer);
            assertEquals(123456789, buffer.readLong());
            var receiver = new CruiseState();
            Object universe = new Object();
            receiver.read(buffer, universe);
            assertEquals("Earth", receiver.anchor);
            assertEquals("test:moon", receiver.courseTarget);
            assertTrue(receiver.courseConflict);
            assertSame(universe, receiver.universe);
            assertEquals(0, buffer.readableBytes());
            assertTrue(receiver.shipCourses.isEmpty()); // Server ownership is not packet data.
        } finally { buffer.release(); }
    }

    @Test
    void everyTruncatedTrailerLeavesReaderAndNavigationUnchanged() {
        var full = new FriendlyByteBuf(Unpooled.buffer());
        try {
            sample().write(full);
            for (int length = 0; length < full.readableBytes(); length++) {
                var buffer = new FriendlyByteBuf(full.copy(0, length));
                try {
                    var receiver = sample();
                    receiver.read(buffer, new Object());
                    assertEquals(0, buffer.readerIndex());
                    assertEquals("", receiver.anchor);
                    assertEquals("", receiver.courseTarget);
                } finally { buffer.release(); }
            }
        } finally { full.release(); }
    }

    @Test
    void legacyVersionFourKeepsNavigationButDropsRetiredPhysicsMetadata() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeInt(0x4d434d31).writeVarInt(4).writeUtf("Earth", 256)
                    .writeVarInt(1000).writeUtf("test:moon", 256).writeBoolean(false)
                    .writeDouble(100).writeDouble(10_000_000);
            var receiver = new CruiseState();
            receiver.read(buffer, new Object());
            assertEquals("Earth", receiver.anchor);
            assertEquals("test:moon", receiver.courseTarget);
            assertFalse(receiver.courseConflict);
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }

    @Test
    void savedOwnershipAndDeferredArrivalSurviveWithoutChangingNativeNbt() {
        var tag = new CompoundTag();
        tag.putLong("nativePosition", 42);
        sample().save(tag);
        var loaded = new CruiseState();
        loaded.load(tag);
        assertEquals(42, tag.getLong("nativePosition"));
        assertEquals(sample().shipCourses, loaded.shipCourses);
        assertEquals(sample().completedCourses, loaded.completedCourses);
        assertEquals(sample().ragdollBodies, loaded.ragdollBodies);
        assertEquals("Earth", loaded.anchor);
    }

    @Test
    void predictionCopiesOnlyNavigationNotServerOwnership() {
        var source = sample();
        source.universe = new Object();
        source.syncWanted = true;
        var prediction = new CruiseState();
        source.copyTo(prediction);
        assertEquals(source.anchor, prediction.anchor);
        assertEquals(source.courseTarget, prediction.courseTarget);
        assertSame(source.universe, prediction.universe);
        assertTrue(prediction.courseConflict);
        assertFalse(prediction.syncWanted);
        assertTrue(prediction.shipCourses.isEmpty());
    }
}
