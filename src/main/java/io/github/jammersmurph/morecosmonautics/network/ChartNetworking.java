package io.github.jammersmurph.morecosmonautics.network;

import io.github.jammersmurph.morecosmonautics.navigation.PlanetChartMenu;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ChartNetworking {
    private ChartNetworking() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(ChartDestinationPayload.TYPE, ChartDestinationPayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof PlanetChartMenu menu
                            && menu.containerId == payload.containerId()) {
                        menu.record(player, payload.dimension(), payload.x(), payload.z());
                    }
                }));
    }
}
