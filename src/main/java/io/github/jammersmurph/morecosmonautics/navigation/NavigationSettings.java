package io.github.jammersmurph.morecosmonautics.navigation;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class NavigationSettings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue CHART_ARRIVAL_HEIGHT;
    public static final ModConfigSpec.IntValue DEEP_SPACE_TRAVEL_TIMESCALE;
    public static final ModConfigSpec.DoubleValue SPACE_SHIP_THRUST_MULTIPLIER;
    public static final ModConfigSpec.IntValue DISTANCE_COMPRESSION;
    public static final ModConfigSpec.DoubleValue OFF_COURSE_SPEED_LIMIT;
    public static final ModConfigSpec.DoubleValue ORBITAL_HEIGHT_LIMIT;
    public static final ModConfigSpec.BooleanValue DISABLE_JETPACK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        DISABLE_JETPACK = builder.comment(
                "Disable only the Cosmonautics jetpack (rocketnautics:jetpack), in every dimension.",
                "Removes recipes producing it, hides creative/JEI entries, and blocks equipping and operation.",
                "Existing stacks remain registered and saved, but cannot provide thrust or backtank air.",
                "Other mods' jetpacks, leg thrusters and ship engines are unaffected.",
                "Server-authoritative and synchronized to clients. Restart the game/server after changing.")
                .worldRestart().define("disableCosmonauticsJetpack", false);
        CHART_ARRIVAL_HEIGHT = builder.comment(
                "Y coordinate for NEW destinations recorded with the hologram navigation chart.",
                "Server-authoritative. Players choose only X and Z.",
                "Changes apply without restarting; previously recorded destinations keep their coordinates.",
                "Choose a height clear of terrain and below the planet's space-transition height.",
                "The chart does not check terrain, buildings or other ships at the destination.")
                .defineInRange("chartArrivalHeight", 1000, 1, 2031);
        DEEP_SPACE_TRAVEL_TIMESCALE = builder.comment(
                "LEGACY / IGNORED: automatic universe time acceleration has been retired.",
                "This key is retained so old configuration files migrate without ambiguity.",
                "Ship acceleration now uses spaceShipThrustMultiplier at native clock speed.",
                "Explicit /rn timescale and /rn reset commands are still respected.")
                .defineInRange("deepSpaceTravelTimescale", 1, 1, 1000);
        SPACE_SHIP_THRUST_MULTIPLIER = builder.comment(
                "Server-side engine thrust multiplier ONLY in rocketnautics:deep_space.",
                "Applies to Cosmonautics ship engines/boosters and Create Propulsion 2.0 engines.",
                "Default 1 retains native engine force. Larger values multiply force, NOT velocity or trip speed.",
                "Reverse thrust is boosted equally. Off-center thrust also produces more torque.",
                "RCS maneuvering thrusters, players, jetpacks, fuel consumption and visuals remain native.",
                "Other dimensions, gravity, atmosphere heights, celestial sizes/distances and clocks are unchanged.",
                "Live setting; 1 restores native engine thrust. Frozen ships cannot use this to bypass freezing.")
                .defineInRange("spaceShipThrustMultiplier", 1.0, 1.0, 1000.0);
        OFF_COURSE_SPEED_LIMIT = builder.comment(
                "Ship-only off-course braking assist in deep-space empty space; m/s of physical cruise.",
                "Default 100; 0 disables. Requires an explicit ship course and loaded ships in the instance.",
                "More than 15 degrees of full 3D course error clamps departure-relative cruise speed",
                "to this value and suspends distance compression until the ship is back on course.",
                "No target means NO speed limit and NO compression. Clearing a course does not restore lost speed.",
                "Preserves direction, native engine force and inherited planetary orbital motion.",
                "No limit near protected bodies, for conflicting/unknown shared courses, in other dimensions,",
                "or under explicit non-1 native clocks. Does not alter local player/equipment velocity.",
                "This actively removes excess orbital cruise velocity, not an autopilot or natural drag model.")
                .defineInRange("offCourseShipSpeedLimit", 100.0, 0.0, 10_000.0);
        ORBITAL_HEIGHT_LIMIT = builder.comment(
                "Ship-only hard orbital height boundary in deep-space empty space, in metres; 0 disables.",
                "Default 10000000 = +/-10000 km in the universe root frame, NOT Minecraft block Y.",
                "Stops outward vertical orbital velocity and clips native/compressed travel at the boundary.",
                "Existing out-of-band ships may return inward but cannot move farther outward; no snap-back.",
                "Automatically widens to include live landable planets and their protected envelopes.",
                "Near-body flight, local player controls, horizontal momentum and non-1 manual clocks stay native.",
                "Independent of plotted courses and distance compression; requires a loaded spacecraft.")
                .defineInRange("deepSpaceShipHeightLimit", 10_000_000.0, 0.0, 1e12);
        DISTANCE_COMPRESSION = builder.comment(
                "Empty-space navigation metres traversed per physical cruise metre; 1 disables.",
                "Default 1000. Keeps planet sizes/positions, native engine force and clock speed unchanged.",
                "Only travel outside protected body/gravity/reentry envelopes is mapped, regardless of gravity frame.",
                "A ship's explicit plotted course gates compression to approaching travel; no course means native 1x.",
                "Added cruise displacement scales by cos(angle)^4; precise target alignment earns the full factor.",
                "Boost fades over 10-15 degrees and stops at 15 degrees, even with physical braking disabled.",
                "Angle uses full 3D cruise alignment; the red chart arrow is only a flattened visualization.",
                "Added travel fades smoothly over the final 100 km outside the target's protected envelope.",
                "Ships sharing one native instance must agree on their course, otherwise travel stays at 1x.",
                "Complete compressed steps are swept against every celestial body to prevent tunneling.",
                "Departure-planet orbital drift is not multiplied. Explicit non-1 native clock overrides suspend mapping.",
                "Hologram distance and motion use nominal navigation units; F3 also shows physical cruise speed.",
                "Experimental: test approaches and braking with disposable ships before using valuable worlds.")
                .defineInRange("deepSpaceDistanceCompression", 1000, 1, 1000);
        SPEC = builder.build();
    }

    private NavigationSettings() {}
}
