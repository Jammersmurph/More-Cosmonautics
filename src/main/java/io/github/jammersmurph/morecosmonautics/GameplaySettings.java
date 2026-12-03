package io.github.jammersmurph.morecosmonautics;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Gameplay values are consulted on the logical server, never trusted from clients. */
public final class GameplaySettings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue DISABLE_REENTRY_DAMAGE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        DISABLE_REENTRY_DAMAGE = builder.comment(
                "Disable Cosmonautics reentry heat damage/ignition and atmospheric Max-Q damage.",
                "Protects living entities AND ship/sublevel blocks from Max-Q removal and explosions.",
                "Max-Q protection applies during ascent as well as descent.",
                "Keeps heat visuals, atmospheric drag, gravity, and normal fire/fall/collision damage unchanged.",
                "In multiplayer, only the server's value controls damage.")
                .define("disableReentryDamage", true);
        SPEC = builder.build();
    }

    private GameplaySettings() {}
}
