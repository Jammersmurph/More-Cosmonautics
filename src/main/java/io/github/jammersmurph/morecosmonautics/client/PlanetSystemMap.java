package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapBody;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapProjection;
import io.github.jammersmurph.morecosmonautics.navigation.ChartOrbitCamera;
import io.github.jammersmurph.morecosmonautics.navigation.ChartClickGesture;
import io.github.jammersmurph.morecosmonautics.navigation.ChartBodyPicking;
import io.github.jammersmurph.morecosmonautics.navigation.ChartHierarchy;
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

/** Interactive 3D chart; native body models and true root-relative positions share one orbit camera. */
public final class PlanetSystemMap extends AbstractWidget {
    private final StarMapData data = new StarMapData();
    private final Supplier<List<PlanetOption>> destinations;
    private final Supplier<ResourceLocation> selected;
    private final Consumer<ResourceLocation> select;
    private final Consumer<ResourceLocation> plot;
    private final ChartOrbitCamera camera = new ChartOrbitCamera();
    private final ChartPlanetRenderer planets = new ChartPlanetRenderer();
    private final ChartClickGesture clicks = new ChartClickGesture();
    private String pressedBody;
    private int pressedButton = -1;
    private double scale, cx, cy;
    private StarMapBody.Point origin;
    private StarMapData.Snapshot snapshot = new StarMapData.Snapshot("", List.of(), null, null);
    private final List<Marker> markers = new ArrayList<>();
    private String focus = "";
    private boolean bodyFocus;
    private double zoom = 1;
    private double panX;
    private double panY;
    private ResourceLocation pendingReveal;
    private StarMapProjection.ScreenPoint shipMarker;
    private Component cursorTooltip;
    private String inspectedBody = "";
    private int inspectorWidth, inspectorHeight;

    public Component cursorTooltip() { return cursorTooltip; }

    private boolean pendingShipFocus;

    public void focusShip() {
        if (snapshot.observer() == null) return;
        snapshot.bodies().stream().min(Comparator.comparingDouble(body ->
                body.position().distance(snapshot.observer()))).ifPresent(body -> {
                    focus = body.parent().isEmpty() ? body.name() : body.parent();
                    bodyFocus = false;
                    resetView();
                    pendingShipFocus = true;
                });
    }

    public PlanetSystemMap(int x, int y, int width, int height, Supplier<List<PlanetOption>> destinations,
            Supplier<ResourceLocation> selected, Consumer<ResourceLocation> select, Consumer<ResourceLocation> plot) {
        super(x, y, width, height, Component.translatable("gui.morecosmonautics.chart.map"));
        this.destinations = destinations;
        this.selected = selected;
        this.select = select;
        this.plot = plot;
    }

    public void system() {
        focus = "";
        bodyFocus = false;
        resetView();
    }

    public void focusSelection() {
        snapshot.bodies().stream().filter(body -> selected.get() != null && selected.get().equals(body.dimension()))
                .findFirst().ifPresent(body -> {
                    boolean inspectSurface = focus.equals(body.name()) && !bodyFocus;
                    focus = body.name();
                    bodyFocus = inspectSurface;
                    resetView();
                });
    }

    public void reveal(ResourceLocation dimension) {
        pendingReveal = dimension;
        inspectedBody = "";
    }

    private void resetView() { zoom = 1; panX = 0; panY = 0; pendingShipFocus = false; }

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
                    bodyFocus = false;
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
            var members = ChartHierarchy.members(snapshot.bodies(), focus);
            List<StarMapBody> shown = snapshot.bodies().stream()
                    .filter(body -> members.contains(body.name())).toList();
            double range = shown.stream().mapToDouble(body -> {
                double distance = body.position().distance(center.position());
                for (var point : body.orbit()) distance = Math.max(distance, point.distance(center.position()));
                return distance;
            }).max().orElse(1);
            range = Math.max(range, planets.radius(center.name()) * 3);
            if (bodyFocus) range = Math.max(1, planets.radius(center.name()) * 3);
            scale = Math.min(width * 0.40, height * 0.40) * zoom / Math.max(1, range);
            cx = getX() + width / 2.0 + panX;
            cy = getY() + height / 2.0 + panY;
            origin = center.position();
            if (pendingShipFocus && snapshot.observer() != null) {
                var shipView = camera.rotate(snapshot.observer(), origin);
                panX = -shipView.x() * scale;
                panY = -shipView.y() * scale;
                cx = getX() + width / 2.0 + panX;
                cy = getY() + height / 2.0 + panY;
                pendingShipFocus = false;
            }
            ResourceLocation selection = selected.get();
            for (StarMapBody body : shown) {
                boolean chosen = selection != null && selection.equals(body.dimension());
                int color = chosen ? 0xff569faf : 0xff344766;
                for (int i = 1; i < body.orbit().size(); i++) {
                    line(graphics, project(body.orbit().get(i - 1)), project(body.orbit().get(i)), color);
                }
                var projected = project(body.position());
                if (Double.isFinite(projected.x()) && Double.isFinite(projected.y())) {
                    double radius = Math.max(4, Math.min(Math.min(width, height) * 0.42,
                            planets.radius(body.name()) * scale));
                    markers.add(new Marker(body, projected, selectable(body), radius,
                            camera.rotate(body.position(), origin).depth(), planets.appearance(body.name(), camera, partialTick)));
                }
            }
            if (snapshot.observer() != null) {
                var ship = project(snapshot.observer());
                shipMarker = ship;
                ResourceLocation course = courseTarget();
                StarMapBody target = snapshot.bodies().stream().filter(body -> course != null
                        && course.equals(body.dimension())).findFirst().orElse(null);
                if (target != null) {
                    var targetPoint = project(target.position());
                    for (int i = 0; i < 24; i++) {
                        double a = i / 24.0, b = (i + 0.6) / 24.0;
                        line(graphics, interpolate(ship, targetPoint, a), interpolate(ship, targetPoint, b), 0xffffce68);
                    }
                }
                var personal = HelmetNavigationHud.target();
                snapshot.bodies().stream().filter(body -> personal.filter(id -> id.equals(body.dimension())).isPresent()
                        && !java.util.Objects.equals(course, body.dimension())).findFirst()
                        .ifPresent(body -> line(graphics, ship, project(body.position()), 0xff53979f));
            }
            // Painter order agrees with picking; native depth handles each model's own faces.
            markers.sort(Comparator.comparingDouble(Marker::depth));
            var labels = new ArrayList<int[]>();
            for (Marker marker : markers) {
                int x = (int) Math.round(marker.point.x());
                int y = (int) Math.round(marker.point.y());
                boolean chosen = selection != null && selection.equals(marker.body.dimension());
                int radius = (int) Math.ceil(marker.radius);
                if (x + radius < getX() || x - radius > getRight()
                        || y + radius < getY() || y - radius > getBottom()) continue;
                if (!planets.draw(graphics, marker.body.name(), x, y, marker.radius, camera, partialTick)) {
                    ring(graphics, x, y, radius, 0xff637c90);
                    graphics.drawCenteredString(font, "…", x, y - 4, 0xff8196a9);
                }
                if (chosen) ring(graphics, x, y, radius + 3, 0xff6ef2ec);
                if (marker.body.dimension() != null && marker.body.dimension().equals(courseTarget())) {
                    ring(graphics, x, y, radius + 6, 0xffffce68);
                }
                String label = font.plainSubstrByWidth(displayName(marker.body), Math.min(110, width - 12));
                int labelWidth = font.width(label);
                int lx = Math.max(getX() + 3, Math.min(getRight() - labelWidth - 3, x + radius + 6));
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
                var motion = snapshot.motion();
                if (motion != null && motion.distance(new StarMapBody.Point(0, 0, 0)) > 1e-8) {
                    var direction = camera.rotate(motion, new StarMapBody.Point(0, 0, 0));
                    shipArrow(graphics, (int) Math.round(shipMarker.x()), (int) Math.round(shipMarker.y()),
                            Math.atan2(direction.y(), direction.x()) + Math.PI / 2);
                } else {
                    graphics.fill((int) shipMarker.x() - 2, (int) shipMarker.y() - 2,
                            (int) shipMarker.x() + 3, (int) shipMarker.y() + 3, 0xffff4b53);
                }
            }
            renderInspector(graphics);
            Marker hover = hovered(mouseX, mouseY);
            boolean hoveringShip = shipMarker != null && isMouseOver(mouseX, mouseY)
                    && !overInspector(mouseX, mouseY)
                    && StarMapProjection.hit(shipMarker, mouseX, mouseY, 7);
            cursorTooltip = hoveringShip ? MapShipTooltip.text(snapshot, selection, this::displayName, Screen.hasShiftDown())
                    : hover == null ? null : MapPlanetTooltip.tooltip(planetInformation(hover.body), hover.selectable);
            graphics.drawString(font, font.plainSubstrByWidth(center.name(), width - 10),
                    getX() + 5, getY() + 5, 0xff8299b5, false);
            graphics.drawString(font, font.plainSubstrByWidth(
                            Component.translatable("gui.morecosmonautics.chart.map_motion_reference", center.name()).getString(), width - 10),
                    getX() + 5, getBottom() - 12, 0xff596d85, false);
        } finally {
            graphics.disableScissor();
        }
    }

    private List<Component> planetInformation(StarMapBody body) {
        var appearance = markers.stream().filter(marker -> marker.body.name().equals(body.name()))
                .map(Marker::appearance).filter(java.util.Objects::nonNull).findFirst().orElse(null);
        String shape = appearance == null ? "" : appearance.sphere() ? "sphere" : "cube";
        PlanetOption option = destinations.get().stream().filter(candidate -> candidate.dimension().equals(body.dimension()))
                .findFirst().orElse(null);
        return MapPlanetTooltip.lines(body, data.information(body.name()).orElse(null), shape, option,
                snapshot.bodies(), snapshot.observer(), this::displayName, Screen.hasShiftDown());
    }

    private void renderInspector(GuiGraphics graphics) {
        inspectorWidth = inspectorHeight = 0;
        if (width < 140 || height < 100) return;
        var body = snapshot.bodies().stream().filter(candidate -> !inspectedBody.isEmpty()
                ? candidate.name().equals(inspectedBody)
                : selected.get() != null && selected.get().equals(candidate.dimension())).findFirst().orElse(null);
        if (body == null) return;
        var font = Minecraft.getInstance().font;
        int panelWidth = Math.min(180, width - 16);
        var rows = new ArrayList<net.minecraft.util.FormattedCharSequence>();
        for (Component line : planetInformation(body)) rows.addAll(font.split(line, panelWidth - 12));
        int visible = Math.min(rows.size(), Math.max(1, (height - 48) / 10));
        inspectorWidth = panelWidth;
        inspectorHeight = visible * 10 + 12;
        int left = getX() + 8, top = getY() + 20;
        graphics.fill(left, top, left + panelWidth, top + inspectorHeight, 0xe80b1723);
        graphics.fill(left, top, left + panelWidth, top + 1, 0xff52798d);
        for (int index = 0; index < visible; index++)
            graphics.drawString(font, rows.get(index), left + 6, top + 6 + index * 10, 0xffd2e1eb, false);
    }

    private boolean overInspector(double x, double y) {
        return inspectorWidth > 0 && x >= getX() + 8 && x < getX() + 8 + inspectorWidth
                && y >= getY() + 20 && y < getY() + 20 + inspectorHeight;
    }

    private StarMapProjection.ScreenPoint project(StarMapBody.Point point) {
        var view = camera.rotate(point, origin);
        return new StarMapProjection.ScreenPoint(cx + view.x() * scale, cy + view.y() * scale);
    }

    public ResourceLocation courseTarget() {
        return snapshot.flight() == null ? null : snapshot.flight().cruise()
                .map(readout -> ResourceLocation.tryParse(readout.target())).orElse(null);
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
        if (!isMouseOver(x, y) || overInspector(x, y)) return null;
        return markers.stream().filter(marker -> marker.appearance == null
                        ? StarMapProjection.hit(marker.point, x, y, marker.radius)
                        : ChartBodyPicking.hit(x - marker.point.x(), y - marker.point.y(), marker.radius,
                                marker.appearance.sphere(), marker.appearance.rotation()))
                .max(Comparator.comparingDouble(Marker::depth)).orElse(null);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!isMouseOver(x, y) || button < 0 || button > 1) return false;
        clicks.press(x, y);
        gestureDragged = false;
        pressedButton = button;
        Marker marker = hovered(x, y);
        pressedBody = marker == null ? null : marker.body.name();
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button != pressedButton) return false;
        Marker marker = hovered(x, y);
        String released = marker == null ? null : marker.body.name();
        boolean doubleClick = clicks.release(button == 0 && java.util.Objects.equals(pressedBody, released)
                ? released : null, x, y, net.minecraft.Util.getMillis());
        if (button == 0 && marker != null && marker.selectable && !gestureDragged) {
            select.accept(marker.body.dimension());
            if (doubleClick) plot.accept(marker.body.dimension());
        }
        if (button == 0 && marker != null && !gestureDragged) inspectedBody = marker.body.name();
        pressedButton = -1;
        gestureDragged = false;
        return true;
    }

    private boolean gestureDragged;

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button != pressedButton) return false;
        clicks.move(x, y);
        gestureDragged = true;
        if (button == 1) camera.orbit(dx, dy);
        else {
            if (Double.isFinite(panX + dx)) panX += dx;
            if (Double.isFinite(panY + dy)) panY += dy;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!isMouseOver(x, y)) return false;
        if (!Double.isFinite(vertical)) return true;
        double nextZoom = ChartOrbitCamera.clampZoom(zoom * Math.pow(1.18, Math.max(-10, Math.min(10, vertical))));
        double baseX = getX() + width / 2.0, baseY = getY() + height / 2.0;
        double ratio = nextZoom / zoom;
        panX = x + (baseX + panX - x) * ratio - baseX;
        panY = y + (baseY + panY - y) * ratio - baseY;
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

    private record Marker(StarMapBody body, StarMapProjection.ScreenPoint point, boolean selectable,
                          double radius, double depth, ChartPlanetRenderer.Appearance appearance) {}
}
