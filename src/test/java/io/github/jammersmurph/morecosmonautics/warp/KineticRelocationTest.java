package io.github.jammersmurph.morecosmonautics.warp;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KineticRelocationTest {
    @Test
    void discardsOnlyDerivedConnectionsWithoutMutatingSavedTemplate() {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("Source", new int[]{20481033, 124, 20483089});
        CompoundTag network = new CompoundTag();
        network.putLong("Id", 5629783841867563132L);
        network.putFloat("Capacity", 69632);
        tag.put("Network", network);
        tag.putFloat("Speed", -256);
        tag.put("Sequence", new CompoundTag());
        tag.putString("id", "createpropulsion:stirling_engine");
        tag.putInt("x", 20481034);
        tag.putInt("y", 124);
        tag.putInt("z", 20487185);
        tag.putInt("Energy", 12000);
        CompoundTag contents = new CompoundTag();
        contents.putString("item", "minecraft:coal");
        tag.put("Inventory", contents);
        tag.put("Tank", contents.copy());
        tag.putInt("TargetSpeed", 256);
        CompoundTag expected = tag.copy();
        for (String key : new String[]{"Source", "Network", "Speed", "Sequence"}) {
            expected.remove(key);
        }

        KineticRelocation.markMoved(tag);
        CompoundTag repaired = KineticRelocation.withoutConnections(tag);
        assertEquals(expected, repaired);
        assertTrue(tag.contains("Network"));
        assertTrue(tag.getBoolean(KineticRelocation.MOVED));
        assertEquals(repaired, KineticRelocation.withoutConnections(repaired));
    }

    @Test
    void onlyMissingReservedPlotsQualifyForSavedWorldRecovery() {
        assertTrue(KineticRelocation.abandonedPlotReference(true, true, false));
        assertFalse(KineticRelocation.abandonedPlotReference(true, true, true));
        assertFalse(KineticRelocation.abandonedPlotReference(true, false, false));
        assertFalse(KineticRelocation.abandonedPlotReference(false, true, false));
    }
}
