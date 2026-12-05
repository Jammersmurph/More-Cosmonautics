package io.github.jammersmurph.morecosmonautics.network;

import io.github.jammersmurph.morecosmonautics.navigation.PlanetChartMenu;
import io.github.jammersmurph.morecosmonautics.client.HelmetNavigationHud;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ChartNetworking {
    private ChartNetworking() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToServer(HelmetTargetPayload.TYPE, HelmetTargetPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof PlanetChartMenu menu
                            && menu.containerId == payload.containerId()) menu.trackHelmet(player, payload.planet());
                }));
        registrar.playToClient(HelmetTargetSyncPayload.TYPE, HelmetTargetSyncPayload.CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        HelmetNavigationHud.setTarget(payload.planet(), payload.coursePlotted())));
        registrar.playToServer(ChartDestinationPayload.TYPE, ChartDestinationPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof PlanetChartMenu menu
                            && menu.containerId == payload.containerId()) {
                        menu.record(player, payload.dimension(), payload.x(), payload.z());
                    }
                }));
        registrar.playToServer(ChartRoutePayload.TYPE, ChartRoutePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof PlanetChartMenu menu
                            && menu.containerId == payload.containerId()) {
                        menu.plot(player, payload.destination());
                    }
                }));
    }
}
