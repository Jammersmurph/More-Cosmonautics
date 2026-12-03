package io.github.jammersmurph.morecosmonautics.client;

import com.playsi.aero_cam_sync.api.AcsHandle;
import com.playsi.aero_cam_sync.api.AeroCamSyncApi;
import com.playsi.aero_cam_sync.api.TiltContext;
import com.playsi.aero_cam_sync.api.TiltSource;
import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** ACS remains the single owner of the camera, aiming rays, throws, and server sync. */
final class CameraSyncBridge implements TiltSource {
    private static AcsHandle handle;

    private CameraSyncBridge() {}

    static void initialize() {
        handle = AeroCamSyncApi.forMod(MoreCosmonautics.MOD_ID);
        handle.addTiltSource(200, new CameraSyncBridge());
    }

    static boolean suppressed(Player player) {
        return handle.state(player, 1.0f).suppressed();
    }

    static String diagnostics(Player player) {
        var state = handle.state(player, 1.0f);
        return "ACS source: " + (state.client() == null ? "none" : state.client().tiltSource())
                + " | tilt applied: " + state.tiltApplied()
                + " | suppressed: " + state.suppressed()
                + " | eye offset: " + state.eyeOffset();
    }

    @Override
    public boolean appliesTo(TiltContext context) {
        return ZeroGView.owns(context.player());
    }

    @Override
    public Quaternionf tilt(TiltContext context) {
        return ZeroGView.cameraTilt(context.player(), context.partialTick());
    }

    @Override
    public Vec3 eyeOffset(TiltContext context) {
        float height = context.player().getEyeHeight();
        Vector3f bodyEye = new Vector3f(0, height, 0);
        Vector3f cameraEye = tilt(context).transform(new Vector3f(0, height, 0));
        // A swimming-sized collision box keeps the vanilla eye. Roll the view
        // around that eye instead of swinging it around the player's feet.
        return new Vec3(bodyEye.x - cameraEye.x, bodyEye.y - cameraEye.y, bodyEye.z - cameraEye.z);
    }
}
