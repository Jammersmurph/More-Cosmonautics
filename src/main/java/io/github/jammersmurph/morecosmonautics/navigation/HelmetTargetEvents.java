package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.network.HelmetTargetSyncPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Player-owned persistence and private synchronization. No client classes on the server path. */
@EventBusSubscriber(modid = MoreCosmonautics.MOD_ID)
public final class HelmetTargetEvents {
    private HelmetTargetEvents() {}

    public static void sync(ServerPlayer player) {
        sync(player, false);
    }

    public static void sync(ServerPlayer player, boolean coursePlotted) {
        PacketDistributor.sendToPlayer(player, new HelmetTargetSyncPayload(
                PersonalPlanetTarget.read(player.getPersistentData()), coursePlotted));
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        if (event.getEntity() instanceof ServerPlayer) {
            PersonalPlanetTarget.write(event.getEntity().getPersistentData(),
                    PersonalPlanetTarget.read(event.getOriginal().getPersistentData()));
        }
    }
}
