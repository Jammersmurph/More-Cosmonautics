package io.github.jammersmurph.morecosmonautics.navigation;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-synchronized navigation, planetary gravity-range and equipment settings. */
public final class NavigationSettings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue CHART_ARRIVAL_HEIGHT;
    public static final ModConfigSpec.BooleanValue DISABLE_JETPACK;
    public static final ModConfigSpec.BooleanValue LIMIT_PLANETARY_GRAVITY_RANGE;
    public static final ModConfigSpec.BooleanValue RESPONSIVE_SHIP_ENGINES;
    public static final ModConfigSpec.BooleanValue EMERGENCY_ORBIT_BRAKE;
    public static final ModConfigSpec.BooleanValue ENABLE_ORBITAL_BRAKE_RECIPE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ENABLE_ORBITAL_BRAKE_RECIPE = builder.comment(
                "Allow recipes producing the Orbital Brake (morecosmonautics:orbital_brake).",
                "False makes it creative/commands-only by removing production recipes at server start and datapack sync.",
                "Keeps its Creative entry, registration, existing stacks, placed blocks and functionality unchanged.",
                "True retains the normal recipe. Server-authoritative; restart the world/server after changing.")
                .worldRestart().define("enableOrbitalBrakeRecipe", true);
        RESPONSIVE_SHIP_ENGINES = builder.comment(
                "EXPERIMENTAL: transfer accepted ship-engine translation to the native orbital queue immediately.",
                "Deep space, native 1x clock, outside protected body regions, and one loaded spacecraft only.",
                "Preserves thrust/fuel/torque and leaves RCS/player equipment native. No course or compression required.",
                "Live server option. False restores native boundary-gated engine-to-orbit handling.")
                .define("responsiveShipEngines", true);
        EMERGENCY_ORBIT_BRAKE = builder.comment(
                "Allow operator /morecosmonautics brake to stop the aboard ship's departure-relative orbital drift.",
                "Explicit emergency assistance, not normal physics: no fuel charge. Engines can accelerate again.",
                "Requires an exclusive loaded spacecraft in deep space, native 1x clock and clear of protected bodies.",
                "Preserves inherited planetary motion, position/date, angular motion, courses and clocks.")
                .define("enableEmergencyOrbitBrake", true);
        LIMIT_PLANETARY_GRAVITY_RANGE = builder.comment(
                "Limit landable planet/moon orbital gravity to 10,000 metres beyond the native reentry shell.",
                "True preserves the addon's shortened range; false restores native Cosmonautics source selection.",
                "Server-authoritative and synchronized to client orbital predictions.",
                "Consulted on each gravity-source selection; does not require restarting.",
                "Does not change gravity strength within range, surface gravity, reentry heights,",
                "planet positions or navigation arrival-completion envelopes.")
                .define("limitPlanetaryGravityRange", true);
        DISABLE_JETPACK = builder.comment(
                "Disable only the Cosmonautics jetpack (rocketnautics:jetpack), in every dimension.",
                "Removes recipes producing it, hides creative/JEI entries, and blocks equipping and operation.",
                "Existing stacks remain registered and saved, but cannot provide thrust or backtank air.",
                "Other mods' jetpacks, leg thrusters and ship engines are unaffected.",
                "Server-authoritative and synchronized to clients. Restart the game/server after changing.")
                .worldRestart().define("disableCosmonauticsJetpack", false);
        CHART_ARRIVAL_HEIGHT = builder.comment(
                "Global CosmoWarp arrival Y, applied when the Warp Drive or Test Drive executes a teleport.",
                "Overrides arrival Y for ALL destinations, including old crystals/cards and points registered on planets.",
                "Saved point data, destination dimension and X/Z are unchanged. Also used by chart recording.",
                "Server-authoritative and live; changing this affects subsequent teleports without restarting.",
                "Choose a height clear of terrain and below the planet's space-transition height.",
                "The chart does not check terrain, buildings or other ships at the destination.")
                .defineInRange("chartArrivalHeight", 1000, 1, 2031);
        SPEC = builder.build();
    }

    private NavigationSettings() {}
}
