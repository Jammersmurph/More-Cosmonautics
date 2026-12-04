package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.navigation.ChartRules;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetChartMenu;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import io.github.jammersmurph.morecosmonautics.navigation.MapPointerCapture;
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
        imageWidth = Math.min(600, Math.max(300, width - 16));
        super.init();
        visible = menu.planets();
        selected = 0;
        ResourceLocation initialSelection = oldSelection == null
                ? ResourceLocation.withDefaultNamespace("overworld") : oldSelection;
        if (initialSelection != null) {
            for (int i = 0; i < visible.size(); i++) {
                if (visible.get(i).dimension().equals(initialSelection)) selected = i;
            }
        }
        addRenderableWidget(Button.builder(Component.literal("<"), button -> cycle(-1))
                .bounds(leftPos + 12, topPos + 42, 18, 18).build());
        planetButton = addRenderableWidget(Button.builder(Component.empty(), button -> cycle(1))
                .bounds(leftPos + 34, topPos + 42, 124, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), button -> cycle(1))
                .bounds(leftPos + 162, topPos + 42, 18, 18).build());
        search = new EditBox(font, leftPos + 12, topPos + 22, 168, 16, text("search"));
        search.setMaxLength(64);
        search.setHint(text("search"));
        search.setResponder(value -> filter());
        addRenderableWidget(search);
        x = coordinateField(leftPos + 24, oldX, "X");
        z = coordinateField(leftPos + 112, oldZ, "Z");
        plotButton = addRenderableWidget(Button.builder(text("plot"), button -> plot())
                .bounds(leftPos + 12, topPos + 86, 110, 18).build());
        plotButton.setTooltip(Tooltip.create(text("route_warning")));
        addRenderableWidget(Button.builder(text("clear_route"), button ->
                PacketDistributor.sendToServer(new ChartRoutePayload(menu.containerId, Optional.empty())))
                .bounds(leftPos + 126, topPos + 86, 54, 18).build());
        writeButton = addRenderableWidget(Button.builder(text("record"), button -> write())
                .bounds(leftPos + 44, topPos + 106, 136, 18).build());
        writeButton.setTooltip(Tooltip.create(text("warning")));
        helmetButton = addRenderableWidget(Button.builder(text("helmet_track"), button -> {
            PlanetOption planet = selectedPlanet();
            if (planet != null) PacketDistributor.sendToServer(
                    new HelmetTargetPayload(menu.containerId, Optional.of(planet.dimension())));
        }).bounds(leftPos + 12, topPos + 220, 110, 14).build());
        helmetButton.setTooltip(Tooltip.create(text("helmet_hint")));
        clearHelmetButton = addRenderableWidget(Button.builder(text("clear_route"), button ->
                PacketDistributor.sendToServer(new HelmetTargetPayload(menu.containerId, Optional.empty())))
                .bounds(leftPos + 126, topPos + 220, 54, 14).build());
        clearHelmetButton.setTooltip(Tooltip.create(text("helmet_clear_hint")));
        starMap = addRenderableWidget(new PlanetSystemMap(leftPos + 196, topPos + 28, imageWidth - 206, 186,
                menu::planets, () -> selectedPlanet() == null ? null : selectedPlanet().dimension(), this::selectPlanet));
        addRenderableWidget(Button.builder(text("map_focus"), button -> starMap.focusSelection())
                .bounds(leftPos + imageWidth - 116, topPos + 6, 50, 18).build())
                .setTooltip(Tooltip.create(text("map_focus_hint")));
        addRenderableWidget(Button.builder(text("map_system"), button -> starMap.system())
                .bounds(leftPos + imageWidth - 62, topPos + 6, 52, 18).build());
        search.setValue(oldSearch);
        filter();
    }

    private EditBox coordinateField(int left, String initial, String label) {
        EditBox field = new EditBox(font, left, topPos + 66, 68, 16, Component.literal(label));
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
            if (mapPointer.pans(button)) starMap.mouseDragged(mouseX, mouseY, button, dx, dy);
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
            graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1,
                    leftPos + slot.x + 17, topPos + slot.y + 17, 0xff0a111a);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), 172),
                titleLabelX, titleLabelY, 0xffb3f2ff, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xffb0bfca, false);
        graphics.drawString(font, "X", 12, 70, 0xffd0e8ee, false);
        graphics.drawString(font, "Z", 100, 70, 0xffd0e8ee, false);
        graphics.drawString(font, font.plainSubstrByWidth(text("map_controls").getString(), imageWidth - 206),
                196, 220, 0xff8299af, false);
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
