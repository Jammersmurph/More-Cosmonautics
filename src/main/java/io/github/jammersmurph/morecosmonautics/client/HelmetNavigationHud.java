package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import io.github.jammersmurph.morecosmonautics.navigation.HelmetWaypointProjection;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationReadout;
import java.util.Optional;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Three short trip lines appended to the native helmet panel, plus one personal bearing marker. */
public final class HelmetNavigationHud {
    private static Optional<ResourceLocation> target = Optional.empty();
    private static Matrix4f projection;
    private static Object viewedLevel;
    private static float partialTick;
    private HelmetNavigationHud() {}

    public static Optional<ResourceLocation> target() { return target; }
    public static void setTarget(Optional<ResourceLocation> selected) { target = selected; }
    public static void setTarget(Optional<ResourceLocation> selected, boolean coursePlotted) {
        target = selected;
        if (coursePlotted && selected.isPresent() && ClientSettings.HELMET_HUD_EXPLICITLY_DISABLED.get()) {
            // Only a successful explicit server-validated Plot, never ordinary login/dimension sync.
            ClientSettings.HELMET_HUD_EXPLICITLY_DISABLED.set(false);
            ClientSettings.HELMET_HUD_EXPLICITLY_DISABLED.save();
        }
    }
    public static void reset() {
        target = Optional.empty();
        resetView();
    }
    public static void resetView() {
        projection = null; viewedLevel = null;
        HelmetNavigationData.reset();
    }

    public static void capture(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !SpaceRules.isDeepSpace(mc.level.dimension().location().toString())) {
            projection = null; viewedLevel = null;
            return;
        }
        projection = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        viewedLevel = mc.level;
    }

    /** Replace only the native world-space velocity square when labeled guides are ready. */
    public static boolean replacesVelocityGuide() {
        var mc = Minecraft.getInstance();
        return target.isPresent() && projection != null && viewedLevel == mc.level
                && mc.player != null && mc.level != null && mc.screen == null && !mc.options.hideGui
                && SpaceRules.isDeepSpace(mc.level.dimension().location().toString())
                && HelmetNavigationData.read(target.get(), partialTick).isPresent();
    }

    /** Called only after native helmet gating and its ORB/ALT/SPD/ECC lines have rendered. */
    public static void render(GuiGraphics graphics, Font font, int x, int y, int color) {
        var mc = Minecraft.getInstance();
        if (target.isEmpty() || mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null
                || !SpaceRules.isDeepSpace(mc.level.dimension().location().toString())) return;
        var trip = HelmetNavigationData.read(target.get(), partialTick);
        if (trip.isEmpty()) return;
        var data = trip.get();
        int available = Math.max(24, Math.min(240, graphics.guiWidth() - x - 12));
        String distance = NavigationReadout.distance(data.distance());
        String suffix = " · " + distance;
        String name = font.plainSubstrByWidth(data.name(), Math.max(12, available - font.width("TRG: " + suffix)));
        Component[] lines = {
                Component.translatable("gui.morecosmonautics.helmet.target", name + suffix),
                Component.translatable(data.matchesShipCourse() ? "gui.morecosmonautics.helmet.speed_course"
                                : "gui.morecosmonautics.helmet.hud_only_speed",
                        Double.isFinite(data.cruiseSpeed()) ? NavigationReadout.speed(data.cruiseSpeed()) : "—",
                        Double.isFinite(data.courseError()) ? String.format(Locale.ROOT, "%.0f", data.courseError()) : "—"),
                eta(data.distance(), data.closingSpeed())
        };
        for (int row = 0; row < lines.length; row++) {
            graphics.drawString(font, font.plainSubstrByWidth(lines[row].getString(), available),
                    x, y + row * 10, color, true);
        }
        graphics.fill(x - 5, y - 2, x - 4, y + 30, 0xbb000000 | color & 0x00ffffff);
        graphics.fill(x - 4, y + 29, x - 1, y + 30, 0xbb000000 | color & 0x00ffffff);
        if (projection != null && viewedLevel == mc.level) {
            HelmetWaypointProjection.project(data.bearing().x, data.bearing().y, data.bearing().z,
                    projection, graphics.guiWidth(), graphics.guiHeight()).ifPresent(marker -> drawMarker(graphics, font, marker));
            var drift = data.cruiseDirection();
            if (drift != null) HelmetWaypointProjection.project(drift.x, drift.y, drift.z,
                    projection, graphics.guiWidth(), graphics.guiHeight()).ifPresent(marker -> drawCruise(graphics, font, marker));
        }
    }

    private static Component eta(double distance, double closing) {
        var seconds = NavigationReadout.etaSeconds(distance, closing);
        return seconds.isPresent() ? Component.translatable("gui.morecosmonautics.helmet.eta", NavigationReadout.duration(seconds.getAsDouble()))
                : Component.translatable("gui.morecosmonautics.helmet.eta_unavailable");
    }

    private static void drawMarker(GuiGraphics graphics, Font font, HelmetWaypointProjection.Marker marker) {
        int color = 0xffffd56a; // Gold hollow target; never confused with the native cyan/orange velocity square.
        int x = (int) Math.round(marker.x()), y = (int) Math.round(marker.y());
        if (!marker.edge()) {
            line(graphics, x, y - 5, x + 5, y, color); line(graphics, x + 5, y, x, y + 5, color);
            line(graphics, x, y + 5, x - 5, y, color); line(graphics, x - 5, y, x, y - 5, color);
        } else {
            double a = marker.angle(), cos = Math.cos(a), sin = Math.sin(a);
            int bx = x - (int) Math.round(9 * cos), by = y - (int) Math.round(9 * sin);
            line(graphics, x, y, bx + (int) Math.round(4 * sin), by - (int) Math.round(4 * cos), color);
            line(graphics, x, y, bx - (int) Math.round(4 * sin), by + (int) Math.round(4 * cos), color);
        }
        Component label = Component.translatable("gui.morecosmonautics.helmet.marker");
        int labelX = Math.max(4, Math.min(graphics.guiWidth() - font.width(label) - 4, x - font.width(label) / 2));
        int labelY = Math.min(graphics.guiHeight() - 12, y + 8);
        graphics.drawString(font, label, labelX, labelY, color, true);
    }
    private static void drawCruise(GuiGraphics graphics, Font font, HelmetWaypointProjection.Marker marker) {
        int color = 0xff79e5ff, x = (int) Math.round(marker.x()), y = (int) Math.round(marker.y());
        line(graphics, x - 5, y, x - 2, y, color); line(graphics, x + 2, y, x + 5, y, color);
        line(graphics, x, y - 5, x, y - 2, color); line(graphics, x, y + 2, x, y + 5, color);
        Component label = Component.translatable("gui.morecosmonautics.helmet.cruise_marker");
        int labelX = Math.max(4, Math.min(graphics.guiWidth() - font.width(label) - 4, x - font.width(label) / 2));
        graphics.drawString(font, label, labelX, Math.max(4, y - 16), color, true);
    }

    private static void line(GuiGraphics graphics, int x, int y, int endX, int endY, int color) {
        int steps = Math.max(Math.abs(endX - x), Math.abs(endY - y));
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0 : (double) i / steps;
            int px = x + (int) Math.round((endX - x) * t), py = y + (int) Math.round((endY - y) * t);
            graphics.fill(px, py, px + 1, py + 1, color);
        }
    }
}
