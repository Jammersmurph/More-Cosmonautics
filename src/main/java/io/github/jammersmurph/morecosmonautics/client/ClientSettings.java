package io.github.jammersmurph.morecosmonautics.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientSettings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue FREE_LOOK;
    public static final ModConfigSpec.BooleanValue EXPERIMENTAL_HYPERSPACE_SKY;
    public static final ModConfigSpec.BooleanValue HELMET_HUD_EXPLICITLY_DISABLED;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        FREE_LOOK = builder.comment("Mouse-only unlocked camera while floating. Does not change movement bindings or thrust.")
                .define("freeLook", true);
        HELMET_HUD_EXPLICITLY_DISABLED = builder.comment(
                "Remember an explicit disable of the native helmet HUD using its toggle key (default Y).",
                "False automatically enables tracking with a selected target and helmet in deep space.",
                "Surface/dimension changes do not count as an explicit disable.",
                "Toggle the HUD back on to clear this preference, or set this value to false.")
                .define("helmetHudExplicitlyDisabled", false);
        EXPERIMENTAL_HYPERSPACE_SKY = builder.comment(
                "EXPERIMENTAL: replace CosmoWarp's screen effect with a surrounding blue hyperspace sky.",
                "Client-only visuals during native warp charging; ships, players and blocks render in front.",
                "Does not add a transit dimension, delay teleportation, or change destinations/physics.",
                "Default off. Disable to immediately restore CosmoWarp's native screen effect.",
                "Requires CosmoWarp 1.1.0's client effect API. Rendering failures fall back to native visuals.")
                .define("experimentalHyperspaceSky", false);
        SPEC = builder.build();
    }

    private ClientSettings() {}
}
