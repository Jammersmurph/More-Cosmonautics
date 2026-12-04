package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.movement.TravelTimeControl;
import io.github.jammersmurph.morecosmonautics.movement.TravelTimeState;
import java.lang.reflect.Method;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;

/** Cached public-API reflection; reads the live controlling body, never a hard-coded planet list. */
public final class TravelTimeBridge {
    private static Api api;

    private TravelTimeBridge() {}

    public static void keepNativeClock(Object instance) throws ReflectiveOperationException {
        if (api == null) {
            api = resolve();
        }
        Object position = api.position.invoke(instance);
        int current = (int) api.timescale.invoke(position);
        var control = ((TravelTimeState) position).morecosmonautics$travelTimeControl();
        apply(instance, position, control, current, control.effective(current, 1, false));
    }

    /** Reports the actual server clock, not merely the configured maximum. Does not modify it. */
    public static String diagnose(ServerPlayer player) {
        if (!SpaceRules.isDeepSpace(player.level().dimension().location().toString())) {
            return "Travel clock: native (outside deep space)";
        }
        try {
            if (api == null) api = resolve();
            Object manager = api.managerInstance.invoke(null, player.getServer());
            Object instance = api.forPosition.invoke(manager, player.getBlockX(), player.getBlockZ());
            if (instance == null) return "Travel clock: no deep-space instance at player";
            Object position = api.position.invoke(instance);
            int actual = (int) api.timescale.invoke(position);
            String frame = (String) api.frameName.invoke(api.frame.invoke(position));
            var control = ((TravelTimeState) position).morecosmonautics$travelTimeControl();
            String policy = control.isOverridden() ? "manual/native override" : "native clock";
            return "Travel clock: actual " + actual + "x | Gravity frame: " + frame + " | " + policy
                    + " | Automatic time acceleration: retired | " + CruiseBridge.describe(position)
                    + "\n" + CruiseBridge.describeNativeImpulse(position);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            return "Travel clock diagnostic unavailable (" + error.getClass().getSimpleName() + ")";
        }
    }

    /** Return an addon-owned clock to native time if the optional bridge stops working. */
    public static void restore(Object instance) throws ReflectiveOperationException {
        if (api == null) return; // No clock could have been changed before resolution completed.
        Object position = api.position.invoke(instance);
        int current = (int) api.timescale.invoke(position);
        var control = ((TravelTimeState) position).morecosmonautics$travelTimeControl();
        apply(instance, position, control, current, control.effective(current, 1, false));
    }

    private static void apply(Object instance, Object position, TravelTimeControl control,
            int current, int effective) throws ReflectiveOperationException {
        if (current == effective) return;
        control.beginInternalChange();
        try {
            api.setTimescale.invoke(position, effective);
        } finally {
            control.endInternalChange();
        }
        api.sync.invoke(instance);
    }

    private static Api resolve() throws ReflectiveOperationException {
        Class<?> instance = Class.forName("dev.devce.rocketnautics.content.orbit.DeepSpaceInstance");
        Method position = instance.getMethod("getPosition");
        Class<?> positionType = position.getReturnType();
        Method manager = instance.getMethod("getManager");
        Method frame = positionType.getMethod("getFrame");
        return new Api(position, positionType.getMethod("getTimescale"),
                positionType.getMethod("setTimescale", int.class), instance.getMethod("forceClientSync"),
                frame, frame.getReturnType().getMethod("getName"),
                manager.getReturnType().getMethod("getInstance", MinecraftServer.class),
                manager.getReturnType().getMethod("getInstanceForPos", int.class, int.class));
    }

    private record Api(Method position, Method timescale, Method setTimescale, Method sync,
                       Method frame, Method frameName,
                       Method managerInstance, Method forPosition) {}
}
