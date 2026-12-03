package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.navigation.ChartRules;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetChartMenu;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import io.github.jammersmurph.morecosmonautics.network.ChartDestinationPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;

/** An independent, texture-free screen; no upstream UI code/assets are bundled. */
public final class PlanetChartScreen extends AbstractContainerScreen<PlanetChartMenu> {
    private EditBox x;
    private EditBox z;
    private EditBox search;
    private Button planetButton;
    private Button writeButton;
    private List<PlanetOption> visible;
    private int selected;

    public PlanetChartScreen(PlanetChartMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 300;
        imageHeight = 240;
        titleLabelX = 12;
        titleLabelY = 8;
        inventoryLabelX = 18;
        inventoryLabelY = 132;
    }

    @Override
    protected void init() {
        String oldX = x == null ? "0" : x.getValue();
        String oldZ = z == null ? "0" : z.getValue();
        String oldSearch = search == null ? "" : search.getValue();
        super.init();
        visible = menu.planets();
        addRenderableWidget(Button.builder(Component.literal("<"), button -> cycle(-1))
                .bounds(leftPos + 12, topPos + 26, 20, 20).build());
        planetButton = addRenderableWidget(Button.builder(Component.empty(), button -> cycle(1))
                .bounds(leftPos + 36, topPos + 26, 228, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), button -> cycle(1))
                .bounds(leftPos + 268, topPos + 26, 20, 20).build());
        search = new EditBox(font, leftPos + 200, topPos + 50, 88, 16, text("search"));
        search.setMaxLength(64);
        search.setHint(text("search"));
        search.setResponder(value -> filter());
        addRenderableWidget(search);
        x = coordinateField(leftPos + 28, oldX, "X");
        z = coordinateField(leftPos + 174, oldZ, "Z");
        writeButton = addRenderableWidget(Button.builder(text("record"), button -> write())
                .bounds(leftPos + 44, topPos + 110, 244, 20).build());
        writeButton.setTooltip(Tooltip.create(text("warning")));
        search.setValue(oldSearch);
        filter();
    }

    private EditBox coordinateField(int left, String initial, String label) {
        EditBox field = new EditBox(font, left, topPos + 72, 114, 18, Component.literal(label));
        field.setMaxLength(10);
        field.setFilter(value -> value.matches("-?[0-9]*"));
        field.setValue(initial);
        field.setResponder(value -> refresh());
        return addRenderableWidget(field);
    }

    private void filter() {
        String query = search.getValue().toLowerCase(Locale.ROOT);
        visible = menu.planets().stream().filter(planet ->
                planet.name().toLowerCase(Locale.ROOT).contains(query)
                        || planet.dimension().toString().contains(query)).toList();
        selected = 0;
        refresh();
    }

    private void cycle(int direction) {
        if (!visible.isEmpty()) {
            selected = Math.floorMod(selected + direction, visible.size());
        }
        refresh();
    }

    private PlanetOption selectedPlanet() {
        return visible == null || visible.isEmpty() ? null : visible.get(selected);
    }

    private void refresh() {
        PlanetOption planet = selectedPlanet();
        if (planetButton != null) {
            planetButton.setMessage(planet == null ? text("no_planets")
                    : Component.literal(font.plainSubstrByWidth(
                            planet.name() + "  (" + (selected + 1) + "/" + visible.size() + ")", 210)));
            planetButton.setTooltip(planet == null ? null : Tooltip.create(
                    Component.literal(planet.name() + " — " + planet.dimension())));
        }
        if (writeButton != null) {
            writeButton.active = planet != null && x != null && z != null
                    && ChartRules.coordinate(x.getValue()).isPresent()
                    && ChartRules.coordinate(z.getValue()).isPresent()
                    && menu.getSlot(0).hasItem();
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
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff17212c);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + 2, 0xff72d9ee);
        for (var slot : menu.slots) {
            graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1,
                    leftPos + slot.x + 17, topPos + slot.y + 17, 0xff0a111a);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xffb3f2ff, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xffb0bfca, false);
        PlanetOption planet = selectedPlanet();
        if (planet != null) {
            graphics.drawString(font, font.plainSubstrByWidth(planet.dimension().toString(), 180),
                    12, 54, 0xff94adbf, false);
        }
        graphics.drawString(font, "X", 12, 77, 0xffd0e8ee, false);
        graphics.drawString(font, "Z", 158, 77, 0xffd0e8ee, false);
        graphics.drawString(font, Component.translatable("gui.morecosmonautics.chart.height", menu.arrivalHeight()),
                12, 96, 0xff94e2dd, false);
        graphics.drawString(font, text("departure"), 18, 226, 0xffb0bfca, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private static Component text(String key) {
        return Component.translatable("gui.morecosmonautics.chart." + key);
    }
}
