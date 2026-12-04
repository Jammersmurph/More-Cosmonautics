package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.movement.OrientationMath;
import io.github.jammersmurph.morecosmonautics.compat.RagdollCompat;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import io.github.jammersmurph.morecosmonautics.network.ViewNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;

/**
 * Mouse-driven view orientation only. Never supplies movement vectors, keybindings
 * or thrust. Vanilla yaw/pitch always describe the actual viewing direction.
 */
public final class ZeroGView {
    private static LocalPlayer owner;
    private static final Quaternionf FRAME = new Quaternionf();
    private static final Quaternionf SENT = new Quaternionf();
    private static boolean cameraBridge;
    private static boolean active;
    private static float lastYaw;
    private static float lastPitch;
    private static float remainingRoll;
    private static int sinceSent;

    private ZeroGView() {}

    public static void useCameraBridge(boolean camera) {
        cameraBridge = camera;
    }

    public static boolean owns(Player player) {
        return active && owner == player
                && ClientSettings.FREE_LOOK.get() && SpaceMovement.isFloating(player);
    }

    public static void preTick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !SpaceMovement.isDeepSpace(player.level())) {
            reset();
            return;
        }
        if (RagdollCompat.isSeated(player)) {
            // Do not decay our old roll over the native ragdoll camera.
            active = false;
            owner = null;
            remainingRoll = 0;
            return;
        }
        if (!ClientSettings.FREE_LOOK.get() || !SpaceMovement.isFloating(player)
                || TiltBridges.suppressed(player)) {
            active = false;
            owner = null;
            remainingRoll *= 0.7f;
            if (Math.abs(remainingRoll) < 0.01f) {
                remainingRoll = 0;
            }
            return;
        }
        if (!active || owner != player) {
            owner = player;
            FRAME.set(OrientationMath.vanilla(player.getYRot(), player.getXRot()))
                    .rotateZ((float) Math.toRadians(remainingRoll));
            active = true;
            sinceSent = 100;
            applyLook();
        }
    }

    public static void postTick() {
        RemoteViews.tick();
        if (owner == null || !owns(owner) || Minecraft.getInstance().isPaused()) {
            return;
        }
        // Server-authoritative sender identity; keep remote body roll separate from movement.
        if (++sinceSent >= 15 || Math.abs(SENT.dot(FRAME)) < 0.99998f) {
            ViewNetworking.send(FRAME);
            SENT.set(FRAME);
            sinceSent = 0;
        }
    }

    public static boolean turn(Player player, double yaw, double pitch) {
        if (!owns(player) || Minecraft.getInstance().isPaused()) {
            return false;
        }
        // Respect teleports/other mods changing the native look angles.
        if (Math.abs(owner.getYRot() - lastYaw) > 0.001f
                || Math.abs(owner.getXRot() - lastPitch) > 0.001f) {
            FRAME.set(OrientationMath.vanilla(owner.getYRot(), owner.getXRot()))
                    .rotateZ((float) Math.toRadians(remainingRoll));
        }
        FRAME.set(OrientationMath.turn(FRAME, (float) yaw * 0.15f, (float) pitch * 0.15f));
        applyLook();
        return true;
    }

    private static void applyLook() {
        OrientationMath.Look look = OrientationMath.look(FRAME, owner.getYRot());
        owner.setYRot(look.yaw());
        owner.setXRot(look.pitch());
        owner.yRotO = look.yaw();
        owner.xRotO = look.pitch();
        lastYaw = look.yaw();
        lastPitch = look.pitch();
        remainingRoll = OrientationMath.rollDegrees(FRAME, look.yaw(), look.pitch());
    }

    public static Quaternionf cameraTilt(Player player, float partialTick) {
        // Mouse input is rendered immediately, like vanilla, not held until the next tick.
        return OrientationMath.cameraTilt(FRAME, player.getYRot(), player.getXRot());
    }

    public static Quaternionf bodyOrientation(Player player, float partialTick) {
        Quaternionf view = owns(player) ? new Quaternionf(FRAME)
                : RemoteViews.frame(player, partialTick);
        return OrientationMath.swimmingBody(view);
    }

    public static float fallbackRoll() {
        return cameraBridge ? 0 : remainingRoll;
    }

    public static void reset() {
        owner = null;
        active = false;
        remainingRoll = 0;
        sinceSent = 0;
        FRAME.identity();
        SENT.identity();
        RemoteViews.clear();
    }
}
