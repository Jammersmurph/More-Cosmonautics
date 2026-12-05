package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.navigation.ChartRules;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetChartMenu;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import io.github.jammersmurph.morecosmonautics.navigation.MapPointerCapture;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationReadout;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import io.github.jammersmurph.morecosmonautics.network.ChartDestinationPayload;
import io.github.jammersmurph.morecosmonautics.network.ChartRoutePayload;
import io.github.jammersmurph.morecosmonautics.network.HelmetTargetPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.ArrayList;

/** An independent, texture-free screen; no upstream UI code/assets are bundled. */
public final class PlanetChartScreen extends AbstractContainerScreen<PlanetChartMenu> {
    private EditBox x;
    private EditBox z;
    private EditBox search;
    private Button planetButton;
    private Button writeButton;
    private Button plotButton;
    private Button helmetButton;
    private Button clearHelmetButton;
    private PlanetSystemMap starMap;
    private List<PlanetOption> visible;
    private int selected;
    private final MapPointerCapture mapPointer = new MapPointerCapture();
    private boolean recording;
    private int listOffset;
    private final List<Button> destinationButtons = new ArrayList<>();

    public PlanetChartScreen(PlanetChartMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 600;
        imageHeight = 236;
        titleLabelX = 12;
        titleLabelY = 8;
        inventoryLabelX = 18;
        inventoryLabelY = 130;
    }

    @Override
    protected void init() {
        mapPointer.clear();
        setDragging(false);
        String oldX = x == null ? "0" : x.getValue();
        String oldZ = z == null ? "0" : z.getValue();
        String oldSearch = search == null ? "" : search.getValue();
        ResourceLocation oldSelection = selectedPlanet() == null ? null : selectedPlanet().dimension();
        imageWidth = Math.max(300, width - 16);
        imageHeight = Math.max(236, height - 16);
        super.init();
        destinationButtons.clear();
        menu.recordingView(recording);
        visible = menu.planets();
        selected = 0;
        ResourceLocation initialSelection = oldSelection == null
                ? ResourceLocation.withDefaultNamespace("overworld") : oldSelection;
        if (initialSelection != null) {
            for (int i = 0; i < visible.size(); i++) {
                if (visible.get(i).dimension().equals(initialSelection)) selected = i;
            }
        }
        addRenderableWidget(Button.builder(text("navigation_tab"), button -> mode(false))
                .bounds(leftPos + 12, topPos + 24, 80, 18).build()).active = recording;
        addRenderableWidget(Button.builder(text("record_tab"), button -> mode(true))
                .bounds(leftPos + 96, topPos + 24, 84, 18).build()).active = !recording;
        Button previous = addRenderableWidget(Button.builder(Component.literal("<"), button -> cycle(-1))
                .bounds(leftPos + 12, topPos + 70, 18, 18).build());
        previous.visible = recording;
        planetButton = addRenderableWidget(Button.builder(Component.empty(), button -> cycle(1))
                .bounds(leftPos + 34, topPos + 70, 124, 18).build());
        planetButton.visible = recording;
        Button next = addRenderableWidget(Button.builder(Component.literal(">"), button -> cycle(1))
                .bounds(leftPos + 162, topPos + 70, 18, 18).build());
        next.visible = recording;
        search = new EditBox(font, leftPos + 12, topPos + 48, 168, 16, text("search"));
        search.setMaxLength(64);
        search.setHint(text("search"));
        search.setResponder(value -> filter());
        addRenderableWidget(search);
        x = coordinateField(leftPos + 24, oldX, "X");
        z = coordinateField(leftPos + 112, oldZ, "Z");
        x.visible = z.visible = recording;
        int actions = topPos + imageHeight - 100;
        plotButton = addRenderableWidget(Button.builder(text("plot"), button -> plot())
                .bounds(leftPos + 12, actions, 110, 18).build());
        plotButton.visible = !recording;
        plotButton.setTooltip(Tooltip.create(text("route_warning")));
        Button clearCourse = addRenderableWidget(Button.builder(text("clear_route"), button ->
                 PacketDistributor.sendToServer(new ChartRoutePayload(menu.containerId, Optional.empty())))
                .bounds(leftPos + 126, actions, 54, 18).build());
        clearCourse.visible = !recording;
        writeButton = addRenderableWidget(Button.builder(text("record"), button -> write())
                .bounds(leftPos + 44, topPos + 106, 136, 18).build());
        writeButton.visible = recording;
        writeButton.setTooltip(Tooltip.create(text("warning")));
        helmetButton = addRenderableWidget(Button.builder(text("helmet_track"), button -> {
            PlanetOption planet = selectedPlanet();
            if (planet != null) PacketDistributor.sendToServer(
                    new HelmetTargetPayload(menu.containerId, Optional.of(planet.dimension())));
        }).bounds(leftPos + 12, actions + 22, 110, 18).build());
        helmetButton.visible = !recording;
        helmetButton.setTooltip(Tooltip.create(text("helmet_hint")));
        clearHelmetButton = addRenderableWidget(Button.builder(text("clear_route"), button ->
                PacketDistributor.sendToServer(new HelmetTargetPayload(menu.containerId, Optional.empty())))
                .bounds(leftPos + 126, actions + 22, 54, 18).build());
        clearHelmetButton.visible = !recording;
        clearHelmetButton.setTooltip(Tooltip.create(text("helmet_clear_hint")));
        if (starMap == null) {
            starMap = new PlanetSystemMap(leftPos + 196, topPos + 28, imageWidth - 206, imageHeight - 48,
                    menu::planets, () -> selectedPlanet() == null ? null : selectedPlanet().dimension(),
                    this::selectPlanet, dimension -> { selectPlanet(dimension); plot(); });
        } else {
            starMap.setX(leftPos + 196);
            starMap.setY(topPos + 28);
            starMap.setWidth(imageWidth - 206);
            starMap.setHeight(imageHeight - 48);
        }
        addRenderableWidget(starMap);
        addRenderableWidget(Button.builder(text("map_focus"), button -> starMap.focusSelection())
                .bounds(leftPos + imageWidth - 116, topPos + 6, 50, 18).build())
                .setTooltip(Tooltip.create(text("map_focus_hint")));
        addRenderableWidget(Button.builder(text("map_system"), button -> starMap.system())
                .bounds(leftPos + imageWidth - 62, topPos + 6, 52, 18).build());
        addRenderableWidget(Button.builder(text("map_ship"), button -> starMap.focusShip())
                .bounds(leftPos + imageWidth - 170, topPos + 6, 50, 18).build());
        if (!recording) {
            int rows = Math.max(1, (imageHeight - 220) / 20);
            for (int row = 0; row < rows; row++) {
                final int index = row;
                destinationButtons.add(addRenderableWidget(Button.builder(Component.empty(), button -> {
                    int target = listOffset + index;
                    if (target < visible.size()) { selected = target; refresh(); revealSelection(); }
                }).bounds(leftPos + 12, topPos + 72 + row * 20, 168, 18).build()));
            }
            int pageY = topPos + 74 + rows * 20;
            addRenderableWidget(Button.builder(Component.literal("↑"), button -> page(-1))
                    .bounds(leftPos + 12, pageY, 28, 16).build());
            addRenderableWidget(Button.builder(Component.literal("↓"), button -> page(1))
                    .bounds(leftPos + 152, pageY, 28, 16).build());
        }
        search.setValue(oldSearch);
        filter();
    }

    private void mode(boolean value) {
        if (!menu.getCarried().isEmpty() || recording == value) return;
        recording = value;
        rebuildWidgets();
    }

    private void page(int direction) {
        listOffset = Math.max(0, Math.min(Math.max(0, visible.size() - destinationButtons.size()),
                listOffset + direction * Math.max(1, destinationButtons.size())));
        refresh();
    }

    private EditBox coordinateField(int left, String initial, String label) {
        EditBox field = new EditBox(font, left, topPos + 88, 68, 16, Component.literal(label));
        field.setMaxLength(10);
        field.setFilter(value -> value.matches("-?[0-9]*"));
        field.setValue(initial);
        field.setResponder(value -> refresh());
        return addRenderableWidget(field);
    }

    private void filter() {
        ResourceLocation keep = selectedPlanet() == null ? null : selectedPlanet().dimension();
        String query = search.getValue().toLowerCase(Locale.ROOT);
        visible = menu.planets().stream().filter(planet ->
                planet.name().toLowerCase(Locale.ROOT).contains(query)
                        || planet.dimension().toString().contains(query)).toList();
        selected = 0;
        listOffset = 0;
        for (int i = 0; i < visible.size(); i++) {
            if (visible.get(i).dimension().equals(keep)) selected = i;
        }
        refresh();
        revealSelection();
    }

    private void cycle(int direction) {
        if (!visible.isEmpty()) {
            selected = Math.floorMod(selected + direction, visible.size());
        }
        refresh();
        revealSelection();
    }

    private void selectPlanet(ResourceLocation dimension) {
        if (search != null && !search.getValue().isEmpty()) search.setValue("");
        for (int i = 0; i < visible.size(); i++) {
            if (visible.get(i).dimension().equals(dimension)) {
                selected = i;
                refresh();
                revealSelection();
                return;
            }
        }
    }

    private void revealSelection() {
        if (starMap != null && selectedPlanet() != null) starMap.reveal(selectedPlanet().dimension());
    }

    private PlanetOption selectedPlanet() {
        return visible == null || visible.isEmpty() ? null : visible.get(selected);
    }

    private void refresh() {
        PlanetOption planet = selectedPlanet();
        for (int row = 0; row < destinationButtons.size(); row++) {
            Button button = destinationButtons.get(row);
            int index = listOffset + row;
            button.visible = index < visible.size();
            if (!button.visible) continue;
            PlanetOption entry = visible.get(index);
            String prefix = entry.dimension().equals(starMap.courseTarget()) ? "◆ "
                    : index == selected ? "› " : "";
            button.setMessage(Component.literal(font.plainSubstrByWidth(prefix + entry.name(), 156)));
            button.setTooltip(Tooltip.create(Component.literal(entry.name())));
        }
        if (planetButton != null) {
            planetButton.setMessage(planet == null ? text("no_planets")
                    : Component.literal(font.plainSubstrByWidth(
                            planet.name(), 112)));
            planetButton.setTooltip(planet == null ? null : Tooltip.create(
                    Component.literal(planet.name() + " — " + planet.dimension())));
        }
        if (writeButton != null) {
            writeButton.active = planet != null && x != null && z != null
                    && ChartRules.coordinate(x.getValue()).isPresent()
                    && ChartRules.coordinate(z.getValue()).isPresent()
                    && menu.getSlot(0).hasItem();
        }
        if (plotButton != null) {
            plotButton.active = planet != null;
        }
        if (helmetButton != null) {
            helmetButton.active = planet != null;
            helmetButton.setMessage(text(planet != null && HelmetNavigationHud.target().filter(planet.dimension()::equals).isPresent()
                    ? "helmet_tracking" : "helmet_track"));
        }
        if (clearHelmetButton != null) clearHelmetButton.active = HelmetNavigationHud.target().isPresent();
    }

    private void plot() {
        PlanetOption planet = selectedPlanet();
        if (planet != null) {
            PacketDistributor.sendToServer(new ChartRoutePayload(menu.containerId, Optional.of(planet.dimension())));
        }
    }

    private void write() {
        PlanetOption planet = selectedPlanet();
        if (planet == null) { return; }
        var parsedX = ChartRules.coordinate(x.getValue());
        var parsedZ = ChartRules.coordinate(z.getValue());
        if (parsedX.isPresent() && parsedZ.isPresent()) {
            PacketDistributor.sendToServer(new ChartDestinationPayload(menu.containerId, planet.dimension(),
                    parsedX.getAsInt(), parsedZ.getAsInt()));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (!recording && mouseX >= leftPos + 12 && mouseX < leftPos + 180
                && mouseY >= topPos + 70 && mouseY < topPos + imageHeight - 136) {
            if (vertical != 0) page(vertical > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        mapPointer.clear();
        setDragging(false);
        if (starMap != null && starMap.isMouseOver(mouseX, mouseY)) {
            // A carried inventory stack must not turn into a map gesture or an accidental drop.
            if (!menu.getCarried().isEmpty()) return true;
            if (mapPointer.begin(true, false, button)) {
                if (starMap.mouseClicked(mouseX, mouseY, button)) {
                    setFocused(starMap);
                    setDragging(button == 0);
                    return true;
                }
                mapPointer.clear();
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        // AbstractContainerScreen consumes drags without forwarding them to focused widgets.
        // Capture at press time, so panning continues when the cursor leaves the map.
        if (starMap != null && mapPointer.owns(button)) {
            starMap.mouseDragged(mouseX, mouseY, button, dx, dy);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (mapPointer.release(button)) {
            if (starMap != null) starMap.mouseReleased(mouseX, mouseY, button);
            setDragging(false);
            return true; // Do not run container drop/quick-craft logic for a map release.
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        // Text input must not trigger the inventory-close/hotbar shortcuts.
        // Escape still closes normally; Tab still changes keyboard focus.
        for (EditBox field : new EditBox[]{x, z, search}) {
            if (field != null && field.isFocused() && key != 256 && key != 258) {
                if (key == 257 && writeButton.active) {
                    write();
                } else {
                    field.keyPressed(key, scanCode, modifiers);
                }
                return true;
            }
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff060b13);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + 188, topPos + imageHeight - 1, 0xff101b27);
        graphics.fill(leftPos + 190, topPos + 8, leftPos + 191, topPos + imageHeight - 8, 0xff30435b);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + 2, 0xff4f8297);
        for (var slot : menu.slots) {
            if (!slot.isActive()) continue;
            ChartSlotStyle.draw(graphics, leftPos + slot.x, topPos + slot.y, slot.index == 0);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 172),
                titleLabelX, titleLabelY, 0xffb3f2ff, false);
        if (recording) {
            graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xffb0bfca, false);
            graphics.drawString(font, "X", 12, 92, 0xffd0e8ee, false);
            graphics.drawString(font, "Z", 100, 92, 0xffd0e8ee, false);
        } else {
            PlanetOption planet = selectedPlanet();
            int detailY = imageHeight - 132;
            graphics.drawString(font, font.plainSubstrByWidth(planet == null
                    ? text("no_planets").getString() : planet.name(), 166), 12, detailY, 0xffb3f2ff, false);
            boolean inSpace = minecraft != null && minecraft.level != null && SpaceMovement.isDeepSpace(minecraft.level);
            if (planet != null && inSpace) {
                HelmetNavigationData.read(planet.dimension(), 0).ifPresent(trip -> {
                    graphics.drawString(font, font.plainSubstrByWidth(NavigationReadout.distance(trip.distance()), 80),
                            12, detailY + 12, 0xffccd8e2, false);
                    var eta = NavigationReadout.etaSeconds(trip.distance(), trip.closingSpeed());
                    String value = "ETA " + (eta.isPresent() ? NavigationReadout.duration(eta.getAsDouble()) : "—");
                    graphics.drawString(font, value, 98, detailY + 12, 0xffccd8e2, false);
                    graphics.drawString(font, Double.isFinite(trip.cruiseSpeed())
                            ? NavigationReadout.speed(trip.cruiseSpeed()) : "—", 12, imageHeight - 50, 0xff9bb3c9, false);
                });
            }
            String course = !inSpace ? text("surface_telemetry").getString()
                    : starMap.courseTarget() == null ? text("no_course").getString()
                    : text("course_active").getString();
            graphics.drawString(font, course, 12, imageHeight - 34, 0xffffce68, false);
        }
        graphics.drawString(font, font.plainSubstrByWidth(text("map_controls").getString(), imageWidth - 206),
                 196, imageHeight - 15, 0xff8299af, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (starMap != null && starMap.isMouseOver(mouseX, mouseY) && starMap.cursorTooltip() != null) {
            graphics.renderTooltip(font, font.split(starMap.cursorTooltip(), Math.max(80, Math.min(300, width - 24))),
                    mouseX, mouseY);
        }
    }

    private static Component text(String key) {
        return Component.translatable("gui.morecosmonautics.chart." + key);
    }
}
