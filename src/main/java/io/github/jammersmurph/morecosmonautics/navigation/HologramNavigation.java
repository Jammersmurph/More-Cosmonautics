package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.PlanetCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class HologramNavigation {
    private HologramNavigation() {}

    public static boolean isTable(Level level, BlockPos pos) {
        return ChartRules.isHologramTable(
                BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString());
    }

    public static void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getEntity().isShiftKeyDown()
                || !isTable(event.getLevel(), event.getPos())
                || BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).toString().equals("create:wrench")) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer player) {
            try {
                var planets = PlanetCatalog.discover(player.getServer());
                var pos = event.getPos().immutable();
                player.openMenu(new SimpleMenuProvider((id, inventory, ignored) ->
                        new PlanetChartMenu(id, inventory, pos, planets),
                        Component.translatable("menu.morecosmonautics.planet_chart")), buffer -> {
                            buffer.writeBlockPos(pos);
                            buffer.writeVarInt(planets.size());
                            planets.forEach(planet -> planet.write(buffer));
                            buffer.writeVarInt(NavigationSettings.CHART_ARRIVAL_HEIGHT.get());
                        });
                MoreCosmonautics.LOGGER.info("Opened hologram planetary chart with {} destinations",
                        planets.size());
            } catch (RuntimeException error) {
                MoreCosmonautics.LOGGER.error("Cannot open hologram navigation chart", error);
                player.displayClientMessage(Component.translatable("message.morecosmonautics.chart.unavailable"), false);
            }
        }
    }

    public static boolean canUse(ServerPlayer player, BlockPos pos) {
        if (!player.level().hasChunkAt(pos) || !isTable(player.level(), pos)) {
            return false;
        }
        try {
            // Ship blocks live in plot coordinates; measure against their world projection.
            Class<?> companion = Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
            Object instance = companion.getField("INSTANCE").get(null);
            Vec3 world = (Vec3) companion.getMethod("projectOutOfSubLevel", Level.class, Vec3.class)
                    .invoke(instance, player.level(), Vec3.atCenterOf(pos));
            return player.distanceToSqr(world) <= 64;
        } catch (ReflectiveOperationException | LinkageError error) {
            return false; // Never bypass the reach check on integration failure.
        }
    }
}
