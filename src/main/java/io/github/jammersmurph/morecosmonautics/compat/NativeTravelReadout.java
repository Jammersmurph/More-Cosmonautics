package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import java.lang.reflect.Method;

/** Status only. Native /rn timescale owns the clock; this bridge has no setters. */
public final class NativeTravelReadout {
    private static Api api;
    private NativeTravelReadout() {}

    public static String diagnose(ServerPlayer player) {
        if (!SpaceRules.isDeepSpace(player.level().dimension().location().toString())) return "Travel clock: native (surface)";
        try {
            if (api == null) {
                Class<?> instance = Class.forName("dev.devce.rocketnautics.content.orbit.DeepSpaceInstance");
                Method position = instance.getMethod("getPosition"), manager = instance.getMethod("getManager");
                Method frame = position.getReturnType().getMethod("getFrame");
                api = new Api(position, position.getReturnType().getMethod("getTimescale"), frame,
                        frame.getReturnType().getMethod("getName"),
                        manager.getReturnType().getMethod("getInstance", MinecraftServer.class),
                        manager.getReturnType().getMethod("getInstanceForPos", int.class, int.class));
            }
            Object manager = api.manager.invoke(null, player.getServer());
            Object instance = api.instance.invoke(manager, player.getBlockX(), player.getBlockZ());
            if (instance == null) return "Travel clock: no deep-space instance";
            Object position = api.position.invoke(instance);
            return "Native orbital clock: " + api.timescale.invoke(position) + "x | Frame: "
                    + api.frameName.invoke(api.frame.invoke(position))
                    + " | Control: /rn timescale <value> or /rn timescale reset\n" + CruiseBridge.describe(position)
                    + "\nResponsive engines: "
                    + io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings.RESPONSIVE_SHIP_ENGINES.get()
                    + " | Emergency brake: "
                    + io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings.EMERGENCY_ORBIT_BRAKE.get();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            return "Native travel readout unavailable (" + error.getClass().getSimpleName() + ")";
        }
    }

    private record Api(Method position, Method timescale, Method frame, Method frameName,
                       Method manager, Method instance) {}
}
