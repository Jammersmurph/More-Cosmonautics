package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridge;
import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import io.github.jammersmurph.morecosmonautics.navigation.CruiseCourse;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationReadout;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3d;

/** Samples the native synchronized universe. No client-supplied coordinates or compartment queries. */
public final class HelmetNavigationData {
    private static Api api;
    private static boolean failed;
    private static Object sampledUniverse;
    private static ResourceLocation sampledTarget;
    private static long sampledAt;
    private static Optional<Trip> cached = Optional.empty();
    private HelmetNavigationData() {}
    public record Trip(String name, Vector3d bearing, double distance, double cruiseSpeed, double closingSpeed,
                       boolean matchesShipCourse, Vector3d cruiseDirection, double courseError) {}

    public static Optional<Trip> read(ResourceLocation target, float partialTick) {
        if (failed) return Optional.empty();
        try {
            if (api == null) api = resolve();
            Object universe = api.universe.invoke(null);
            if (universe == null || !(boolean) api.hasPosition.invoke(null)) return Optional.empty();
            long now = System.nanoTime();
            if (universe == sampledUniverse && target.equals(sampledTarget) && now - sampledAt < 50_000_000L) return cached;
            Object planet = api.byDimension.invoke(universe, ResourceKey.create(Registries.DIMENSION, target));
            if (planet == null) return Optional.empty();
            Object received = api.received.invoke(null), date = api.date.invoke(null, partialTick);
            Object frame = api.frame.invoke(received);
            Vector3d observer = vector(api.observer.invoke(received, date));
            Vector3d bearing = vector(api.planetPosition.invoke(planet, date, frame)).sub(observer);
            double distance = bearing.length();
            if (!bearing.isFinite() || !Double.isFinite(distance) || distance <= 1e-8) return Optional.empty();
            int clock = (int) api.timescale.invoke(received);
            Object orbit = api.orbit.invoke(received);
            Vector3d velocity = vector(CruiseBridge.navigationVelocity(received, date, frame,
                    api.velocity.invoke(api.orbitPv.invoke(orbit, date, frame))));
            Vector3d targetVelocity = vector(api.velocity.invoke(api.planetPv.invoke(planet, date, frame)));
            var measured = NavigationReadout.measure(bearing.x, bearing.y, bearing.z, velocity.x, velocity.y, velocity.z,
                    targetVelocity.x, targetVelocity.y, targetVelocity.z, clock);
            Object cruise = CruiseBridge.cruiseVelocity(received, date, frame);
            Vector3d cruiseVector = cruise == null ? null : vector(cruise).mul(Math.signum(clock));
            double cruiseSpeed = cruiseVector == null ? Double.NaN : cruiseVector.length() * Math.abs((double) clock);
            double courseError = cruiseVector == null ? Double.NaN : CruiseCourse.alignmentDegrees(
                    new Vector(bearing.x, bearing.y, bearing.z), new Vector(cruiseVector.x, cruiseVector.y, cruiseVector.z));
            String name = (String) api.name.invoke(api.tree.invoke(planet));
            sampledUniverse = universe;
            sampledTarget = target;
            sampledAt = now;
            return cached = Optional.of(new Trip(name, bearing, distance, cruiseSpeed,
                    measured.map(NavigationReadout.Motion::closingMetersPerSecond).orElse(Double.NaN),
                    target.toString().equals(CruiseBridge.shipCourse(received)), cruiseVector, courseError));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            MoreCosmonautics.LOGGER.warn("Personal helmet navigation unavailable; native helmet HUD remains intact", error);
            return Optional.empty();
        }
    }

    public static void reset() {
        failed = false; sampledUniverse = null; sampledTarget = null; sampledAt = 0; cached = Optional.empty();
    }
    private static Vector3d vector(Object value) throws ReflectiveOperationException {
        return new Vector3d((double) api.x.invoke(value), (double) api.y.invoke(value), (double) api.z.invoke(value));
    }
    private static Api resolve() throws ReflectiveOperationException {
        Class<?> handler = Class.forName("dev.devce.rocketnautics.client.DeepSpaceHandler");
        Method received = handler.getMethod("getReceivedPosition"), universe = handler.getMethod("getUniverse");
        Class<?> pos = received.getReturnType();
        Method frame = pos.getMethod("getFrame"), time = pos.getMethod("getLocalUniverseTime"), orbit = pos.getMethod("getOrbit");
        Class<?> date = time.getReturnType(), frameType = frame.getReturnType();
        Method planet = universe.getReturnType().getMethod("getPlanetByDimension", ResourceKey.class);
        Class<?> body = planet.getReturnType();
        Method position = body.getMethod("getPosition", date, frameType), tree = body.getMethod("frame");
        Method pv = orbit.getReturnType().getMethod("getPVCoordinates", date, frameType);
        Class<?> vector = position.getReturnType();
        return new Api(universe, handler.getMethod("hasReceivedPosition"), received, handler.getMethod("getRenderDate", float.class),
                planet, frame, pos.getMethod("getPosition", date), position, orbit, pv,
                body.getMethod("getPVCoordinates", date, frameType), pv.getReturnType().getMethod("getVelocity"),
                pos.getMethod("getTimescale"), tree, tree.getReturnType().getMethod("getName"),
                vector.getMethod("getX"), vector.getMethod("getY"), vector.getMethod("getZ"));
    }
    private record Api(Method universe, Method hasPosition, Method received, Method date, Method byDimension,
                       Method frame, Method observer, Method planetPosition, Method orbit, Method orbitPv,
                       Method planetPv, Method velocity, Method timescale, Method tree, Method name,
                       Method x, Method y, Method z) {}
}
