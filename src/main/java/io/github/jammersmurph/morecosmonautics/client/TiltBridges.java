package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

/** The only entry point to optional client APIs; no optional types in its signatures. */
public final class TiltBridges {
    private static boolean camera;
    private static boolean body;

    private TiltBridges() {}

    public static void initialize() {
        camera = ModList.get().isLoaded("aero_cam_sync");
        body = ModList.get().isLoaded("aero_player_tilt");
        if (camera) {
            CameraSyncBridge.initialize();
        }
        if (body) {
            PlayerTiltBridge.initialize();
        }
        ZeroGView.useCameraBridge(camera);
        MoreCosmonautics.LOGGER.info("Zero-G presentation: Camera Sync={}, Player Tilt={}", camera, body);
        if (!camera) {
            MoreCosmonautics.LOGGER.info("Camera Sync absent: using the native camera-roll event");
        }
    }

    public static boolean bodyDriven(Player player) {
        return body && PlayerTiltBridge.drives(player);
    }

    public static void floorBootsTick(Player player) {
        if (body) FloorBoots.tick(player);
    }

    public static void clearFloorBoots() {
        if (body) FloorBoots.clear();
    }

    public static boolean suppressed(Player player) {
        return camera && CameraSyncBridge.suppressed(player)
                || body && PlayerTiltBridge.suppressed();
    }

    public static String diagnostics(Player player) {
        return "Free view: " + ZeroGView.owns(player) + " | APT body driven: " + bodyDriven(player)
                + " | " + (camera ? CameraSyncBridge.diagnostics(player) : "ACS not installed");
    }
}
