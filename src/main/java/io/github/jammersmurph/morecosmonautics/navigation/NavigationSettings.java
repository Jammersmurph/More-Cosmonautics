package io.github.jammersmurph.morecosmonautics.navigation;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class NavigationSettings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue CHART_ARRIVAL_HEIGHT;
    public static final ModConfigSpec.IntValue DEEP_SPACE_TRAVEL_TIMESCALE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        CHART_ARRIVAL_HEIGHT = builder.comment(
                "Y coordinate for NEW destinations recorded with the hologram navigation chart.",
                "Server-authoritative. Players choose only X and Z.",
                "Changes apply without restarting; previously recorded destinations keep their coordinates.",
                "Choose a height clear of terrain and below the planet's space-transition height.",
                "The chart does not check terrain, buildings or other ships at the destination.")
                .defineInRange("chartArrivalHeight", 1000, 1, 2031);
        DEEP_SPACE_TRAVEL_TIMESCALE = builder.comment(
                "Time acceleration for new deep-space instances (1 = native real-time).",
                "Raises the universe clock so the same distances take less REAL time.",
                "Thruster force, ship momentum, planet positions, sizes and skies are unchanged.",
                "Applies only to instances still using the native default; /rn timescale overrides",
                "are preserved. Set to 1 to disable this addon's compression.")
                .defineInRange("deepSpaceTravelTimescale", 20, 1, 1000);
        SPEC = builder.build();
    }

    private NavigationSettings() {}
}
