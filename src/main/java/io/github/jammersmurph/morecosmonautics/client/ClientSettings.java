package io.github.jammersmurph.morecosmonautics.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientSettings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue FREE_LOOK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        FREE_LOOK = builder.comment("Mouse-only unlocked camera while floating. Does not change movement bindings or thrust.")
                .define("freeLook", true);
        SPEC = builder.build();
    }

    private ClientSettings() {}
}
