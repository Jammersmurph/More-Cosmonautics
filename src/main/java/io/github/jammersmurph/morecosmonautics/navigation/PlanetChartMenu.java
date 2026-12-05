package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.ChartWarpPoints;
import io.github.jammersmurph.morecosmonautics.compat.PlanetCatalog;
import io.github.jammersmurph.morecosmonautics.compat.ShipCruiseBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class PlanetChartMenu extends AbstractContainerMenu {
    private final SimpleContainer medium = new SimpleContainer(1);
    private final BlockPos table;
    private final List<PlanetOption> planets;
    private final DataSlot height;
    private final boolean serverSide;
    private long lastWrite = Long.MIN_VALUE;
    private long lastPlot = Long.MIN_VALUE;
    private long lastHelmetWrite = Long.MIN_VALUE;
    private boolean recordingView;

    /** Client presentation only; slot indexes and server inventory validation remain unchanged. */
    public void recordingView(boolean value) { recordingView = value; }

    public PlanetChartMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), readPlanets(buffer), buffer.readVarInt());
    }

    public PlanetChartMenu(int id, Inventory inventory, BlockPos table, List<PlanetOption> planets) {
        this(id, inventory, table, planets, NavigationSettings.CHART_ARRIVAL_HEIGHT.get());
    }

    private PlanetChartMenu(int id, Inventory inventory, BlockPos table, List<PlanetOption> planets, int initialHeight) {
        super(ChartMenus.PLANET_CHART.get(), id);
        this.table = table;
        this.planets = List.copyOf(planets);
        serverSide = !inventory.player.level().isClientSide();
        height = addDataSlot(DataSlot.standalone());
        height.set(initialHeight);
        addSlot(new Slot(medium, 0, 18, 108) {
            @Override public boolean mayPlace(ItemStack stack) { return ChartWarpPoints.isMedium(stack); }
            @Override public int getMaxStackSize() { return 1; }
            @Override public boolean isActive() { return serverSide || recordingView; }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 18 + column * 18, 142 + row * 18) {
                    @Override public boolean isActive() { return serverSide || recordingView; }
                });
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 18 + column * 18, 200) {
                @Override public boolean isActive() { return serverSide || recordingView; }
            });
        }
    }

    private static List<PlanetOption> readPlanets(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > ChartRules.MAX_PLANETS) {
            throw new IllegalArgumentException("Invalid planet list size");
        }
        var planets = new ArrayList<PlanetOption>(count);
        for (int i = 0; i < count; i++) {
            planets.add(PlanetOption.read(buffer));
        }
        return planets;
    }

    public List<PlanetOption> planets() { return planets; }
    public int arrivalHeight() { return height.get(); }

    @Override
    public boolean stillValid(Player player) {
        return !(player instanceof ServerPlayer server) || HologramNavigation.canUse(server, table);
    }

    @Override
    public void broadcastChanges() {
        // Live config changes are reflected in an already-open screen as well.
        if (height != null && serverSide) {
            height.set(NavigationSettings.CHART_ARRIVAL_HEIGHT.get());
        }
        super.broadcastChanges();
    }

    public void record(ServerPlayer player, ResourceLocation dimension, int x, int z) {
        if (player.containerMenu != this || !stillValid(player) || player.isSpectator()) {
            return;
        }
        long tick = player.level().getGameTime();
        if (lastWrite != Long.MIN_VALUE && tick - lastWrite < 5) {
            return;
        }
        lastWrite = tick;
        if (Math.abs((long) x) > ChartRules.COORDINATE_LIMIT || Math.abs((long) z) > ChartRules.COORDINATE_LIMIT) {
            tell(player, "coordinates");
            return;
        }
        try {
            // Re-read after /reload; never trust client names, dimensions or Y coordinates.
            PlanetOption planet = PlanetCatalog.discover(player.getServer()).stream()
                    .filter(option -> option.dimension().equals(dimension)).findFirst().orElse(null);
            if (planet == null) {
                tell(player, "unavailable");
                return;
            }
            var level = player.getServer().getLevel(ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, dimension));
            int y = NavigationSettings.CHART_ARRIVAL_HEIGHT.get();
            height.set(y);
            BlockPos arrival = ChartRules.arrival(x, z, y);
            if (level == null || !level.getWorldBorder().isWithinBounds(arrival)) {
                tell(player, "coordinates");
                return;
            }
            if (!ChartWarpPoints.isMedium(medium.getItem(0))) {
                tell(player, "insert");
                return;
            }
            ItemStack written = ChartWarpPoints.record(medium.getItem(0), planet, arrival);
            if (written.isEmpty()) {
                tell(player, "full");
                return;
            }
            medium.setItem(0, written);
            broadcastChanges();
            player.displayClientMessage(Component.translatable("message.morecosmonautics.chart.recorded",
                    planet.name(), x, y, z), false);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.error("Cannot write planetary chart destination", error);
            tell(player, "unavailable");
        }
    }

    public void plot(ServerPlayer player, Optional<ResourceLocation> destination) {
        if (player.containerMenu != this || !stillValid(player) || player.isSpectator()) {
            return;
        }
        long tick = player.level().getGameTime();
        if (lastPlot != Long.MIN_VALUE && tick - lastPlot < 5) {
            return;
        }
        lastPlot = tick;
        try {
            PlanetOption planet = destination.isEmpty() ? null
                    : PlanetCatalog.discover(player.getServer()).stream()
                            .filter(option -> option.dimension().equals(destination.get())).findFirst().orElse(null);
            if (destination.isPresent() && planet == null) {
                tell(player, "unavailable");
                return;
            }
            var blockEntity = player.level().getBlockEntity(table);
            if (blockEntity == null) return;
            // Check the synchronization API before modifying any persistent data.
            var sendData = blockEntity.getClass().getMethod("sendData");
            ShipCruiseBridge.plot(blockEntity, destination);
            ChartRoute.write(blockEntity.getPersistentData(), destination);
            blockEntity.setChanged();
            sendData.invoke(blockEntity);
            if (planet != null) {
                // Explicit Plot selects the caller's helmet target, never another crew member's.
                PersonalPlanetTarget.write(player.getPersistentData(), destination);
                HelmetTargetEvents.sync(player, true);
            }
            player.displayClientMessage(planet == null
                    ? Component.translatable("message.morecosmonautics.chart.route_cleared")
                    : Component.translatable("message.morecosmonautics.chart.route_plotted", planet.name()), false);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.error("Cannot update hologram course", error);
            tell(player, "unavailable");
        }
    }

    public void trackHelmet(ServerPlayer player, Optional<ResourceLocation> destination) {
        if (player.containerMenu != this || !stillValid(player) || player.isSpectator()) return;
        long tick = player.level().getGameTime();
        if (lastHelmetWrite != Long.MIN_VALUE && tick - lastHelmetWrite < 5) return;
        lastHelmetWrite = tick;
        try {
            PlanetOption planet = destination.isEmpty() ? null : PlanetCatalog.discover(player.getServer()).stream()
                    .filter(option -> option.dimension().equals(destination.get())).findFirst().orElse(null);
            if (destination.isPresent() && planet == null) { tell(player, "unavailable"); return; }
            PersonalPlanetTarget.write(player.getPersistentData(), destination);
            HelmetTargetEvents.sync(player);
            player.displayClientMessage(planet == null
                    ? Component.translatable("message.morecosmonautics.helmet.cleared")
                    : Component.translatable("message.morecosmonautics.helmet.tracking", planet.name()), true);
        } catch (RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Cannot set personal helmet target", error);
            tell(player, "unavailable");
        }
    }

    private static void tell(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("message.morecosmonautics.chart." + key), false);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) { return ItemStack.EMPTY; }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index == 0 ? !moveItemStackTo(stack, 1, slots.size(), true)
                : !ChartWarpPoints.isMedium(stack) || !moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) { slot.set(ItemStack.EMPTY); } else { slot.setChanged(); }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            clearContainer(player, medium);
        }
    }
}
