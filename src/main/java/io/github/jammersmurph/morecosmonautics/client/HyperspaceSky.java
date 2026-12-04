package io.github.jammersmurph.morecosmonautics.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * A camera-centered world sky, drawn BEFORE blocks/entities, not a framebuffer overlay.
 * The tunnel axis is captured once at charge start, so looking around reveals its sides.
 * Native warp packets remain the sole authority for starting/stopping this visual.
 */
public final class HyperspaceSky {
    private static final int RINGS = 64;
    private static final int SEGMENTS = 128;
    private static final long SAFETY_TIMEOUT = 120_000_000_000L;
    private static Method isActive;
    private static boolean resolved;
    private static boolean failed;
    private static boolean charging;
    private static boolean rendered;
    private static long started;
    private static final Quaternionf orientation = new Quaternionf();

    private HyperspaceSky() {}

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        rendered = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientSettings.EXPERIMENTAL_HYPERSPACE_SKY.get()
                || minecraft.level == null || minecraft.player == null) {
            charging = false;
            return;
        }
        try {
            if (!nativeActive()) {
                charging = false;
                return;
            }
            long now = System.nanoTime();
            if (!charging) {
                started = now;
                charging = true;
                orientation.set(event.getCamera().rotation()).rotateY((float) Math.PI);
            }
            // A lost stop packet must not strand the player inside our replacement.
            if (now - started > SAFETY_TIMEOUT) {
                return;
            }
            draw(event.getModelViewMatrix(), (now - started) / 1_000_000_000.0);
            rendered = true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            failed = true;
            MoreCosmonautics.LOGGER.warn(
                    "Experimental hyperspace sky disabled for this session; using CosmoWarp's native effect",
                    exception);
        }
    }

    private static boolean nativeActive() throws ReflectiveOperationException {
        if (failed) {
            return false;
        }
        if (!resolved) {
            resolved = true;
            if (ModList.get().isLoaded("cosmowarp")) {
                isActive = Class.forName("dev.waco0311.cosmowarp.client.WarpEffectClient")
                        .getMethod("isActive");
            }
        }
        return isActive != null && (boolean) isActive.invoke(null);
    }

    /** Only suppress the native overlay after our sky actually rendered this frame. */
    public static boolean replaceNativeEffect() {
        boolean replace = rendered && !failed && ClientSettings.EXPERIMENTAL_HYPERSPACE_SKY.get()
                && Minecraft.getInstance().level != null;
        rendered = false;
        return replace;
    }

    public static void reset() {
        charging = false;
        rendered = false;
        // Keep API/render failures latched until a client restart; do not retry every frame/login.
    }

    private static void draw(Matrix4f view, double seconds) {
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        var previousShader = RenderSystem.getShader();
        float[] color = RenderSystem.getShaderColor().clone();
        try {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder buffer = Tesselator.getInstance().begin(
                    VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            Vector3f point = new Vector3f();
            for (int ring = 0; ring < RINGS; ring++) {
                double a = Math.PI * ring / RINGS;
                double b = Math.PI * (ring + 1) / RINGS;
                for (int segment = 0; segment < SEGMENTS; segment++) {
                    double u = Math.PI * 2 * segment / SEGMENTS;
                    double v = Math.PI * 2 * (segment + 1) / SEGMENTS;
                    vertex(buffer, view, point, a, u, seconds);
                    vertex(buffer, view, point, b, u, seconds);
                    vertex(buffer, view, point, b, v, seconds);
                    vertex(buffer, view, point, a, v, seconds);
                }
            }
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally {
            RenderSystem.setShader(() -> previousShader);
            RenderSystem.setShaderColor(color[0], color[1], color[2], color[3]);
            RenderSystem.depthMask(depthMask);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        }
    }

    private static void vertex(BufferBuilder buffer, Matrix4f view, Vector3f point,
            double polar, double azimuth, double seconds) {
        float radius = 100;
        point.set((float) (radius * Math.sin(polar) * Math.cos(azimuth)),
                (float) (radius * Math.sin(polar) * Math.sin(azimuth)),
                (float) (radius * Math.cos(polar))).rotate(orientation);
        buffer.addVertex(view, point.x, point.y, point.z)
                .setColor(HyperspaceSkyMath.color(polar, azimuth, seconds));
    }
}
