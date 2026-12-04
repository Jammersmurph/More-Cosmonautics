package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationReadout;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3d;
import net.minecraft.ChatFormatting;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridge;
import java.util.ArrayList;
import java.util.Locale;

/** Read-only sampling of the same synchronized orbital state used by the native magenta vector. */
public final class HologramTelemetry {
    private static Api api;
    private static boolean failed;

    private HologramTelemetry() {}

    public static List<Component> read(BlockEntity table, Object planet, Object date, Object frame,
            double dx, double dy, double dz, boolean debug) {
        double range = Math.hypot(Math.hypot(dx, dy), dz);
        Component distance = Double.isFinite(range)
                ? Component.translatable("gui.morecosmonautics.chart.motion_range", NavigationReadout.distance(range))
                : Component.translatable("gui.morecosmonautics.chart.distance_unavailable");
        // Distance uses the live native hologram coordinates and never requires the optional
        // velocity bridge. Do not resolve/debug-sample that bridge with F3 closed.
        if (!debug) return List.of(distance);
        if (table == null || table.getLevel() == null) return unavailable(distance);
        if (!SpaceRules.isDeepSpace(table.getLevel().dimension().location().toString())) {
            return List.of(distance, Component.translatable("gui.morecosmonautics.chart.motion_surface"));
        }
        if (failed) return unavailable(distance);
        try {
            if (api == null) api = resolve();
            if (!(boolean) api.hasPosition.invoke(null)) return unavailable(distance);
            Object position = api.received.invoke(null);
            int scale = (int) api.timescale.invoke(position);
            Object orbit = api.orbit.invoke(position);
            Vector3d velocity = vector(CruiseBridge.navigationVelocity(position, date, frame,
                    api.velocity.invoke(api.orbitPv.invoke(orbit, date, frame))));
            Vector3d targetVelocity = vector(api.velocity.invoke(api.planetPv.invoke(planet, date, frame)));
            var measured = NavigationReadout.measure(dx, dy, dz, velocity.x, velocity.y, velocity.z,
                    targetVelocity.x, targetVelocity.y, targetVelocity.z, scale);
            if (measured.isEmpty()) return unavailable(distance);
            var motion = measured.get();
            String state = Math.abs(motion.closingMetersPerSecond()) < 0.05 ? "motion_steady"
                    : motion.closingMetersPerSecond() > 0 ? "motion_approaching" : "motion_receding";
            String frameName = (String) api.name.invoke(frame);
            var lines = new ArrayList<Component>(List.of(
                    distance,
                    Component.translatable("gui.morecosmonautics.chart." + state,
                            NavigationReadout.speed(Math.abs(motion.closingMetersPerSecond())))
                            .withStyle(motion.closingMetersPerSecond() > 0.05
                                    ? ChatFormatting.GREEN : ChatFormatting.GOLD),
                    Component.translatable("gui.morecosmonautics.chart.motion_speed",
                            NavigationReadout.speed(motion.speedMetersPerSecond())),
                    Component.translatable("gui.morecosmonautics.chart.motion_clock", scale, frameName),
                    Component.translatable("gui.morecosmonautics.chart.motion_legend")));
            CruiseBridge.readout(position, date).ifPresent(readout -> {
                lines.add(Component.translatable("gui.morecosmonautics.chart.cruise_physical",
                        NavigationReadout.speed(readout.physicalSpeed())));
                lines.add(Component.translatable("gui.morecosmonautics.chart.cruise_navigation",
                        NavigationReadout.speed(readout.navigationSpeed()),
                        String.format(Locale.ROOT, "%.1f", readout.activeFactor())));
            });
            return lines;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            MoreCosmonautics.LOGGER.warn("Hologram motion readout unavailable; bearing overlay remains active", error);
            return unavailable(distance);
        }
    }

    private static List<Component> unavailable(Component distance) {
        return List.of(distance, Component.translatable("gui.morecosmonautics.chart.motion_unavailable"));
    }

    private static Vector3d vector(Object value) throws ReflectiveOperationException {
        return new Vector3d((double) api.x.invoke(value), (double) api.y.invoke(value), (double) api.z.invoke(value));
    }

    private static Api resolve() throws ReflectiveOperationException {
        Class<?> handler = Class.forName("dev.devce.rocketnautics.client.DeepSpaceHandler");
        Method received = handler.getMethod("getReceivedPosition");
        Class<?> position = received.getReturnType();
        Method orbit = position.getMethod("getOrbit");
        Class<?> date = Class.forName("dev.devce.rocketnautics.shaded.orekit.time.AbsoluteDate");
        Class<?> frame = Class.forName("dev.devce.rocketnautics.shaded.orekit.frames.Frame");
        Class<?> planet = Class.forName("dev.devce.rocketnautics.content.orbit.universe.CubePlanet");
        Class<?> pv = Class.forName("dev.devce.rocketnautics.shaded.orekit.utils.PVCoordinates");
        Method velocity = pv.getMethod("getVelocity");
        Class<?> vector = velocity.getReturnType();
        return new Api(handler.getMethod("hasReceivedPosition"), received, position.getMethod("getTimescale"),
                orbit, orbit.getReturnType().getMethod("getPVCoordinates", date, frame),
                planet.getMethod("getPVCoordinates", date, frame), velocity, vector.getMethod("getX"),
                vector.getMethod("getY"), vector.getMethod("getZ"), frame.getMethod("getName"));
    }

    private record Api(Method hasPosition, Method received, Method timescale, Method orbit,
                       Method orbitPv, Method planetPv, Method velocity, Method x, Method y, Method z, Method name) {}
}
