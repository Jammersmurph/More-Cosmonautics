package io.github.jammersmurph.morecosmonautics.compat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Deferred Sputnik controls, following the supplied MIT-licensed CreateVC persistence fix.
 * Keep uncreated controls in their original NBT slots until native node setup creates them. */
public final class PendingNodeControls {
    private ListTag pending;
    private int next;

    public void clear() { pending = null; next = 0; }

    public void remember(CompoundTag saved, int available) {
        clear();
        var controls = saved.getList("elements", Tag.TAG_COMPOUND);
        if (controls.size() > available) {
            pending = controls.copy();
            next = available;
        }
    }

    @FunctionalInterface
    public interface Load { void accept(int index, CompoundTag saved); }

    public void restore(int available, boolean hasRegistries, Load load) {
        if (pending == null) return;
        while (next < pending.size() && next < available) {
            CompoundTag saved = pending.getCompound(next);
            if (saved.contains("item") && !hasRegistries) return;
            load.accept(next, saved.copy());
            next++;
        }
        if (next == pending.size()) clear();
    }

    public void preserve(CompoundTag saved) {
        if (pending == null) return;
        ListTag current = saved.getList("elements", Tag.TAG_COMPOUND);
        ListTag merged = new ListTag();
        for (int i = 0; i < Math.max(current.size(), pending.size()); i++) {
            if (i >= next && i < pending.size()) merged.add(pending.getCompound(i).copy());
            else if (i < current.size()) merged.add(current.getCompound(i).copy());
        }
        saved.put("elements", merged);
    }
}
