package io.github.jammersmurph.morecosmonautics;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Gameplay values are consulted on the logical server, never trusted from clients. */
public final class GameplaySettings {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue DISABLE_REENTRY_DAMAGE;
    public static final ModConfigSpec.BooleanValue ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR;
    public static final ModConfigSpec.BooleanValue MAGNETIC_STABILIZERS_HALT_ROTATION;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        MAGNETIC_STABILIZERS_HALT_ROTATION = builder.comment(
                "Opt in: powered Cosmonautics magnetic stabilizers immediately cancel ship rotation instead of capped damping.",
                "False retains native stabilizer behavior. Applies in every dimension, only while the stabilizer is powered.",
                "Does not stop linear/orbital movement, lock orientation, or change other engines/controls.",
                "Live logical-server option; no restart required.")
                .define("magneticStabilizersHaltRotation", false);
        ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR = builder.comment(
                "EXPERIMENTAL: anchor the player to the sublevel floor only while its compartment has generator gravity.",
                "True + active generator: Player Tilt magnetic attachment to the owning ship's local-UP floors only.",
                "Walls, ceilings, terrain and other ships are not magnetic. Uses native boots movement/tilt while attached.",
                "Before attachment or if boots APIs are unavailable, retain floor-relative gravity/pose/collision fallback.",
                "False + active generator: normal world-down compartment gravity, without addon floor anchoring.",
                "Generator off: no artificial gravity or floor anchoring, regardless of this option.",
                "Requires Player Tilt; without it, active generators still provide normal gravity.",
                "Live server-side toggle, synchronized to clients; no restart required.",
                "Does not change surface gravity, ragdolls, oxygen, thrust or saved coordinates.")
                .define("anchorPlayerToSublevelFloor", false);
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
