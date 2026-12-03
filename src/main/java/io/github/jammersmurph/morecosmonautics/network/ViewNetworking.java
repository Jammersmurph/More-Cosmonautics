package io.github.jammersmurph.morecosmonautics.network;

import io.github.jammersmurph.morecosmonautics.client.RemoteViews;
import io.github.jammersmurph.morecosmonautics.movement.OrientationMath;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

public final class ViewNetworking {
    private static final Map<ServerPlayer, Long> LAST_TICK = new WeakHashMap<>();

    private ViewNetworking() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playBidirectional(ViewFramePayload.TYPE, ViewFramePayload.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    Quaternionf frame = payload.orientation();
                    if (!OrientationMath.valid(frame)) {
                        return;
                    }
                    frame.normalize();
                    if (context.player() instanceof ServerPlayer player) {
                        if (!SpaceMovement.isFloating(player)) {
                            return;
                        }
                        long time = player.level().getGameTime();
                        if (LAST_TICK.getOrDefault(player, Long.MIN_VALUE) == time) {
                            return;
                        }
                        LAST_TICK.put(player, time);
                        PacketDistributor.sendToPlayersTrackingEntity(player,
                                ViewFramePayload.of(player.getId(), frame));
                    } else {
                        // This branch runs only on a receiving client. No client class
                        // is initialized by dedicated-server registration.
                        RemoteViews.receive(payload.entityId(), frame);
                    }
                }));
    }

    public static void send(Quaternionf frame) {
        PacketDistributor.sendToServer(ViewFramePayload.of(0, frame));
    }

    public static void clear() {
        LAST_TICK.clear();
    }
}
