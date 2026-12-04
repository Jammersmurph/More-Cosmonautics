package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapBody;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapProjection;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Angled schematic map; every marker and sampled orbital curve comes from the live universe. */
public final class PlanetSystemMap extends AbstractWidget {
    private final StarMapData data = new StarMapData();
    private final Supplier<List<PlanetOption>> destinations;
    private final Supplier<ResourceLocation> selected;
    private final Consumer<ResourceLocation> select;
    private StarMapData.Snapshot snapshot = new StarMapData.Snapshot("", List.of(), null, null);
    private final List<Marker> markers = new ArrayList<>();
    private String focus = "";
    private double zoom = 1;
    private double panX;
    private double panY;
    private ResourceLocation pendingReveal;
    private StarMapProjection.ScreenPoint shipMarker;
    private Component cursorTooltip;

    public Component cursorTooltip() { return cursorTooltip; }

    public PlanetSystemMap(int x, int y, int width, int height, Supplier<List<PlanetOption>> destinations,
            Supplier<ResourceLocation> selected, Consumer<ResourceLocation> select) {
        super(x, y, width, height, Component.translatable("gui.morecosmonautics.chart.map"));
        this.destinations = destinations;
        this.selected = selected;
        this.select = select;
    }

    public void system() {
        focus = "";
        resetView();
    }

    public void focusSelection() {
        snapshot.bodies().stream().filter(body -> selected.get() != null && selected.get().equals(body.dimension()))
                .findFirst().ifPresent(body -> {
                    boolean hasChildren = snapshot.bodies().stream().anyMatch(child -> child.parent().equals(body.name()));
                    focus = hasChildren ? body.name() : body.parent();
                    resetView();
                });
    }

    public void reveal(ResourceLocation dimension) {
        pendingReveal = dimension;
    }

    private void resetView() { zoom = 1; panX = 0; panY = 0; }

    private boolean selectable(StarMapBody body) {
        return body.dimension() != null && destinations.get().stream()
                .anyMatch(planet -> planet.dimension().equals(body.dimension()));
    }

    private String displayName(StarMapBody body) {
        return destinations.get().stream().filter(option -> option.dimension().equals(body.dimension()))
                .map(PlanetOption::name).findFirst().orElse(body.name());
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var font = Minecraft.getInstance().font;
        snapshot = data.snapshot(focus, partialTick);
        focus = snapshot.focus();
        if (pendingReveal != null && !snapshot.bodies().isEmpty()) {
            snapshot.bodies().stream().filter(body -> pendingReveal.equals(body.dimension())).findFirst().ifPresent(body -> {
                if (!body.name().equals(focus) && !body.parent().equals(focus)) {
                    focus = body.parent();
                    resetView();
                }
            });
            pendingReveal = null;
            snapshot = data.snapshot(focus, partialTick);
            focus = snapshot.focus();
        }
        markers.clear();
        cursorTooltip = null;
        setTooltip(null); // Screen renders this at the actual cursor, not the widget's menu anchor.
        shipMarker = null;
        graphics.fill(getX(), getY(), getRight(), getBottom(), 0xff02040a);
        graphics.enableScissor(getX(), getY(), getRight(), getBottom());
        try {
            for (int i = 0; i < 160; i++) {
                int x = getX() + Math.floorMod(i * 73427 + 1103, Math.max(1, width));
                int y = getY() + Math.floorMod(i * 21961 + 607, Math.max(1, height));
                graphics.fill(x, y, x + 1, y + 1, i % 9 == 0 ? 0xffa4b4c6 : 0xff29303d);
            }
            StarMapBody center = snapshot.bodies().stream().filter(body -> body.name().equals(focus)).findFirst().orElse(null);
            if (center == null) {
                setTooltip(null);
                graphics.drawCenteredString(font, Component.translatable(data.unavailable()
                                ? "gui.morecosmonautics.chart.map_unavailable" : "gui.morecosmonautics.chart.map_loading"),
                        getX() + width / 2, getY() + height / 2, 0xff9bb3c9);
                return;
            }
            List<StarMapBody> shown = snapshot.bodies().stream()
                    .filter(body -> body.name().equals(focus) || body.parent().equals(focus)).toList();
            double range = shown.stream().mapToDouble(body -> {
                double distance = body.position().distance(center.position());
                for (var point : body.orbit()) distance = Math.max(distance, point.distance(center.position()));
                return distance;
            }).max().orElse(1);
            double scale = Math.min(width * 0.44, height * 0.78) * zoom / Math.max(1, range);
            double cx = getX() + width / 2.0 + panX;
            double cy = getY() + height / 2.0 + panY;
            ResourceLocation selection = selected.get();
            for (StarMapBody body : shown) {
                boolean chosen = selection != null && selection.equals(body.dimension());
                int color = chosen ? 0xff569faf : 0xff344766;
                for (int i = 1; i < body.orbit().size(); i++) {
                    line(graphics, StarMapProjection.project(body.orbit().get(i - 1), center.position(), scale, cx, cy),
                            StarMapProjection.project(body.orbit().get(i), center.position(), scale, cx, cy), color);
                }
                var projected = StarMapProjection.project(body.position(), center.position(), scale, cx, cy);
                if (Double.isFinite(projected.x()) && Double.isFinite(projected.y())) {
                    markers.add(new Marker(body, projected, selectable(body)));
                }
            }
            if (snapshot.observer() != null) {
                var ship = StarMapProjection.project(snapshot.observer(), center.position(), scale, cx, cy);
                shipMarker = ship;
                Marker target = markers.stream().filter(marker -> selection != null
                        && selection.equals(marker.body.dimension())).findFirst().orElse(null);
                if (target != null) {
                    for (int i = 0; i < 24; i++) {
                        double a = i / 24.0, b = (i + 0.6) / 24.0;
                        line(graphics, interpolate(ship, target.point, a), interpolate(ship, target.point, b), 0xff53bebf);
                    }
                }
            }
            // Draw farther screen positions first; hit testing still chooses the closest marker.
            markers.sort(Comparator.comparingDouble(marker -> marker.point.y()));
            var labels = new ArrayList<int[]>();
            for (Marker marker : markers) {
                int x = (int) Math.round(marker.point.x());
                int y = (int) Math.round(marker.point.y());
                boolean chosen = selection != null && selection.equals(marker.body.dimension());
                if (chosen) ring(graphics, x, y, 8, 0xff6ef2ec);
                planet(graphics, marker.body, x, y, marker.body.star() ? 5 : chosen ? 4 : 3);
                if (x < getX() - 8 || x > getRight() + 8 || y < getY() - 8 || y > getBottom() + 8) continue;
                String label = font.plainSubstrByWidth(displayName(marker.body), Math.min(110, width - 12));
                int labelWidth = font.width(label);
                int lx = Math.max(getX() + 3, Math.min(getRight() - labelWidth - 3, x + 9));
                int ly = y - 4;
                for (int attempt = 0; attempt < 8; attempt++) {
                    final int row = ly;
                    boolean overlaps = labels.stream().anyMatch(rect -> lx < rect[2] && lx + labelWidth > rect[0]
                            && row < rect[3] && row + 10 > rect[1]);
                    if (!overlaps) break;
                    ly = y - 4 + (attempt % 2 == 0 ? 1 : -1) * (attempt / 2 + 1) * 11;
                }
                if (ly >= getY() && ly + 10 < getBottom()) {
                    graphics.drawString(font, label, lx, ly, chosen ? 0xffa9fff4
                            : marker.selectable || marker.body.star() ? 0xffdbe5ef : 0xff8494a8, true);
                    labels.add(new int[]{lx, ly, lx + labelWidth, ly + 10});
                }
            }
            // Position marker goes LAST: a planet at the same map coordinate must not hide it.
            if (shipMarker != null && shipMarker.x() >= getX() - 6 && shipMarker.x() <= getRight() + 6
                    && shipMarker.y() >= getY() - 6 && shipMarker.y() <= getBottom() + 6) {
                var angle = StarMapProjection.motionAngle(snapshot.motion());
                if (angle.isPresent()) {
                    shipArrow(graphics, (int) Math.round(shipMarker.x()), (int) Math.round(shipMarker.y()),
                            angle.getAsDouble());
                } else {
                    graphics.fill((int) shipMarker.x() - 2, (int) shipMarker.y() - 2,
                            (int) shipMarker.x() + 3, (int) shipMarker.y() + 3, 0xffff4b53);
                }
            }
            Marker hover = hovered(mouseX, mouseY);
            boolean hoveringShip = shipMarker != null && isMouseOver(mouseX, mouseY)
                    && StarMapProjection.hit(shipMarker, mouseX, mouseY, 7);
            cursorTooltip = hoveringShip ? MapShipTooltip.text(snapshot, selection, this::displayName, Screen.hasShiftDown())
                    : hover == null ? null : Component.literal(displayName(hover.body))
                    .append(Component.translatable(hover.selectable
                            ? "gui.morecosmonautics.chart.map_select_hint"
                            : "gui.morecosmonautics.chart.map_inspect_hint"));
            graphics.drawString(font, font.plainSubstrByWidth(center.name(), width - 10),
                    getX() + 5, getY() + 5, 0xff8299b5, false);
            graphics.drawString(font, font.plainSubstrByWidth(
                            Component.translatable("gui.morecosmonautics.chart.map_motion_reference", center.name()).getString(), width - 10),
                    getX() + 5, getBottom() - 12, 0xff596d85, false);
        } finally {
            graphics.disableScissor();
        }
    }

    /** Ship position and the departure-relative cruise direction used by the boost. */
    private static void shipArrow(GuiGraphics graphics, int cx, int cy, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        for (int pass = 0; pass < 2; pass++) {
            for (int y = -5; y <= 3; y++) {
                int half = (y + 6) / 2;
                for (int x = -half; x <= half; x++) {
                    if (y > 0 && Math.abs(x) < y) continue;
                    int px = cx + (int) Math.round(x * cos - y * sin);
                    int py = cy + (int) Math.round(x * sin + y * cos);
                    if (pass == 0) {
                        graphics.fill(px - 1, py - 1, px + 2, py + 2, 0xff29090d);
                    } else {
                        graphics.fill(px, py, px + 1, py + 1,
                                y < -2 ? 0xffffb0a4 : 0xffff4b53);
                    }
                }
            }
        }
    }

    private static StarMapProjection.ScreenPoint interpolate(StarMapProjection.ScreenPoint a,
            StarMapProjection.ScreenPoint b, double t) {
        return new StarMapProjection.ScreenPoint(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t);
    }

    private Marker hovered(double x, double y) {
        if (!isMouseOver(x, y)) return null;
        return markers.stream().filter(marker -> StarMapProjection.hit(marker.point, x, y, 9))
                .min(Comparator.comparingDouble(marker -> Math.hypot(marker.point.x() - x, marker.point.y() - y))).orElse(null);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 1 && isMouseOver(x, y)) {
            Marker marker = hovered(x, y);
            if (marker != null) { focus = marker.body.name(); resetView(); }
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public void onClick(double mouseX, double mouseY, int button) {
        Marker marker = hovered(mouseX, mouseY);
        if (marker != null && marker.selectable) select.accept(marker.body.dimension());
    }

    @Override
    protected void onDrag(double x, double y, double dx, double dy) {
        // Cursor-anchored zoom can legitimately place the centre well off-screen.
        // Do not snap it back to the old pan bounds on the next drag.
        if (Double.isFinite(panX + dx)) panX += dx;
        if (Double.isFinite(panY + dy)) panY += dy;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!isMouseOver(x, y)) return false;
        double nextZoom = StarMapProjection.clampZoom(zoom * Math.pow(1.18, vertical));
        double baseX = getX() + width / 2.0, baseY = getY() + height / 2.0;
        var center = StarMapProjection.zoomAt(new StarMapProjection.ScreenPoint(baseX + panX, baseY + panY),
                x, y, zoom, nextZoom);
        panX = center.x() - baseX;
        panY = center.y() - baseY;
        zoom = nextZoom;
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    private void line(GuiGraphics graphics, StarMapProjection.ScreenPoint a, StarMapProjection.ScreenPoint b, int color) {
        StarMapProjection.clip(a, b, getX(), getY(), getRight() - 1, getBottom() - 1).ifPresent(segment -> {
            int x = (int) Math.round(segment.start().x()), y = (int) Math.round(segment.start().y());
            int endX = (int) Math.round(segment.end().x()), endY = (int) Math.round(segment.end().y());
            int dx = Math.abs(endX - x), dy = -Math.abs(endY - y);
            int sx = x < endX ? 1 : -1, sy = y < endY ? 1 : -1;
            int error = dx + dy;
            while (true) {
                graphics.fill(x, y, x + 1, y + 1, color);
                if (x == endX && y == endY) break;
                int twice = 2 * error;
                if (twice >= dy) { error += dy; x += sx; }
                if (twice <= dx) { error += dx; y += sy; }
            }
        });
    }

    private static void ring(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int i = 0; i < 48; i++) {
            int x = cx + (int) Math.round(Math.cos(i * Math.PI / 24) * radius);
            int y = cy + (int) Math.round(Math.sin(i * Math.PI / 24) * radius);
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static void planet(GuiGraphics graphics, StarMapBody body, int cx, int cy, int radius) {
        if (body.star()) {
            for (int glow = 15; glow >= 7; glow -= 2) ring(graphics, cx, cy, glow, 0x307d7940);
        }
        int hash = body.name().hashCode();
        int r = body.star() ? 255 : 70 + Math.floorMod(hash, 110);
        int g = body.star() ? 248 : 85 + Math.floorMod(hash >> 8, 110);
        int b = body.star() ? 185 : 105 + Math.floorMod(hash >> 16, 100);
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                if (x * x + y * y > radius * radius) continue;
                double shade = body.star() ? 1 : 0.60 + 0.30 * (radius - x) / (2.0 * radius)
                        + Math.floorMod(hash + x * 17 + y * 31, 5) * 0.025;
                int color = 0xff000000 | (int) (r * shade) << 16 | (int) (g * shade) << 8 | (int) (b * shade);
                graphics.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, color);
            }
        }
    }

    private record Marker(StarMapBody body, StarMapProjection.ScreenPoint point, boolean selectable) {}
}
