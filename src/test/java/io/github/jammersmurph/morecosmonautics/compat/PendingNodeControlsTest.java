package io.github.jammersmurph.morecosmonautics.compat;

import java.util.ArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PendingNodeControlsTest {
    private static CompoundTag saved(String... values) {
        var tag = new CompoundTag();
        var controls = new ListTag();
        for (String value : values) {
            var control = new CompoundTag();
            control.putString("value", value);
            controls.add(control);
        }
        tag.put("elements", controls);
        return tag;
    }

    @Test
    void lateControlsRestoreExactlyOnceAndNeverOverwriteLaterEdits() {
        var pending = new PendingNodeControls();
        var original = saved("eager", "channel", "script");
        pending.remember(original, 1);
        original.getList("elements", 10).getCompound(1).putString("value", "wrong");
        var restored = new ArrayList<String>();
        pending.restore(2, true, (index, tag) -> restored.add(index + ":" + tag.getString("value")));
        pending.restore(3, true, (index, tag) -> restored.add(index + ":" + tag.getString("value")));
        pending.restore(3, true, (index, tag) -> fail("Must not restore a user's edited control twice"));
        assertEquals(java.util.List.of("1:channel", "2:script"), restored);
    }

    @Test
    void itemControlsWaitForRegistriesAndMissingControlsSurviveAnEarlySave() {
        var pending = new PendingNodeControls();
        var original = saved("item-frequency", "text");
        original.getList("elements", 10).getCompound(0).putString("item", "minecraft:iron_ingot");
        pending.remember(original, 0);
        pending.restore(2, false, (index, tag) -> fail("Item registries unavailable"));
        var early = saved("default");
        pending.preserve(early);
        assertEquals(original, early);
        var restored = new ArrayList<CompoundTag>();
        pending.restore(2, true, (index, tag) -> restored.add(tag));
        assertEquals(2, restored.size());
        assertEquals("minecraft:iron_ingot", restored.getFirst().getString("item"));
    }

    @Test
    void earlySaveKeepsEditsToRestoredControlsAndPreservesOnlyThePendingTail() {
        var pending = new PendingNodeControls();
        pending.remember(saved("old", "saved-later"), 1);
        var early = saved("edited");
        pending.preserve(early);
        assertEquals(saved("edited", "saved-later"), early);
        pending.clear();
        var fresh = saved("new");
        pending.preserve(fresh);
        assertEquals(saved("new"), fresh);
    }
}
