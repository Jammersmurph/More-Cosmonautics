package io.github.jammersmurph.morecosmonautics.warp;

import net.minecraft.nbt.CompoundTag;

/** Only derived Create connection data is discarded, never machine contents/settings. */
public final class KineticRelocation {
    public static final String MOVED = "morecosmonautics:rebuild_kinetics";

    private KineticRelocation() {}

    public static CompoundTag markMoved(CompoundTag tag) {
        tag.putBoolean(MOVED, true);
        return tag;
    }

    public static CompoundTag withoutConnections(CompoundTag tag) {
        CompoundTag clean = tag.copy();
        clean.remove(MOVED);
        clean.remove("Source");
        clean.remove("Network");
        clean.remove("Speed");
        clean.remove("Sequence");
        return clean;
    }

    public static boolean abandonedPlotReference(boolean ownerIsPlot, boolean referenceInPlotSpace,
                                                  boolean referencePlotExists) {
        return ownerIsPlot && referenceInPlotSpace && !referencePlotExists;
    }
}
