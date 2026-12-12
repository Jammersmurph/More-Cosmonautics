package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.minecraft.commands.Commands;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import io.github.jammersmurph.morecosmonautics.movement.GravityTrace;
import io.github.jammersmurph.morecosmonautics.compat.JetpackGate;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;

@EventBusSubscriber(modid = MoreCosmonautics.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void beforeTick(ClientTickEvent.Pre event) {
        TiltBridges.floorBootsTick(Minecraft.getInstance().player);
        ZeroGView.preTick();
    }

    @SubscribeEvent
    public static void afterTick(ClientTickEvent.Post event) {
        ZeroGView.postTick();
        var player = Minecraft.getInstance().player;
        if (player != null) {
            GravityTrace.record(player, "client-tick-end", "");
            GravityTrace.tick(player);
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        TiltBridges.clearFloorBoots();
        ZeroGView.reset();
        GravityTrace.clear();
        HyperspaceSky.reset();
        HelmetNavigationHud.reset();
    }

    @SubscribeEvent
    public static void hyperspaceSky(RenderLevelStageEvent event) {
        HyperspaceSky.render(event);
        HelmetNavigationHud.capture(event);
    }

    @SubscribeEvent
    public static void respawn(ClientPlayerNetworkEvent.Clone event) {
        TiltBridges.clearFloorBoots();
        GravityTrace.clear();
        HyperspaceSky.reset();
        HelmetNavigationHud.resetView();
    }

    @SubscribeEvent
    public static void alignSwimmingHead(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        if (SpaceMovement.isFloating(player)) {
            player.yBodyRot = player.yHeadRot;
            player.yBodyRotO = player.yHeadRotO;
        }
    }

    @SubscribeEvent
    public static void withoutCameraSync(ViewportEvent.ComputeCameraAngles event) {
        if (event.getCamera().getEntity() == Minecraft.getInstance().player) {
            event.setRoll(event.getRoll() + ZeroGView.fallbackRoll());
        }
    }

    @SubscribeEvent
    public static void registerDiagnostics(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("morecosmonauticsgravitytrace").executes(context -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return 0;
            GravityTrace.start(player);
            player.displayClientMessage(Component.literal(
                    "Recording 4 seconds of gravity/movement to latest.log. Release movement keys; no physics changed."),
                    false);
            return 1;
        }));
        event.getDispatcher().register(Commands.literal("morecosmonauticsview").executes(context -> {
            var player = Minecraft.getInstance().player;
            if (player == null) {
                return 0;
            }
            String report = TiltBridges.diagnostics(player);
            MoreCosmonautics.LOGGER.info("Zero-G view diagnostic: {}", report);
            player.displayClientMessage(Component.literal(report), false);
            return 1;
        }));
    }

    @SubscribeEvent
    public static void disabledJetpackHint(ItemTooltipEvent event) {
        if (JetpackGate.blocked(event.getItemStack())) {
            event.getToolTip().add(Component.translatable("message.morecosmonautics.jetpack_disabled")
                    .withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent
    public static void warpDepartureHint(ItemTooltipEvent event) {
        var item = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (!item.getNamespace().equals("cosmowarp")) return;
        String tooltip = switch (item.getPath()) {
            case "warp_drive", "test_drive", "creative_drive" -> "tooltip.morecosmonautics.warp.departure";
            case "hyper_drive" -> "tooltip.morecosmonautics.warp.hyperspace_entry";
            default -> null;
        };
        if (tooltip != null) event.getToolTip().add(Component.translatable(tooltip).withStyle(ChatFormatting.GRAY));
    }
}
