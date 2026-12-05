package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.navigation.ChartRules;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapBody;
import io.github.jammersmurph.morecosmonautics.navigation.ChartHierarchy;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridge;

/** Uses the native server-synchronized client universe; no hard-coded planets or invented orbits. */
public final class StarMapData {
    private static Api api;
    private boolean failed;
    private Object previousUniverse;
    private long updated;
    private Snapshot cached = new Snapshot("", List.of(), null, null);
    private Map<String, BodyInfo> information = Map.of();

    public record BodyInfo(double radius, double parentDistance, double periodSeconds) {}
    public Optional<BodyInfo> information(String name) { return Optional.ofNullable(information.get(name)); }

    public record Flight(StarMapBody.Point velocity, Map<ResourceLocation, StarMapBody.Point> targetVelocities,
                         int timescale, Optional<CruiseBridge.Readout> cruise, String compressionStatus) {
        public Flight { targetVelocities = Map.copyOf(targetVelocities); }
    }

    public record Snapshot(String focus, List<StarMapBody> bodies, StarMapBody.Point observer,
                           StarMapBody.Point motion, Flight flight) {
        public Snapshot { bodies = List.copyOf(bodies); }
        public Snapshot(String focus, List<StarMapBody> bodies, StarMapBody.Point observer, StarMapBody.Point motion) {
            this(focus, bodies, observer, motion, null);
        }
    }

    public boolean unavailable() { return failed; }

    public Snapshot snapshot(String requestedFocus, float partialTick) {
        if (failed) return cached;
        try {
            if (api == null) api = resolve();
            Object universe = api.universe.invoke(null);
            if (universe == null) {
                previousUniverse = null;
                information = Map.of();
                return cached = new Snapshot("", List.of(), null, null);
            }
            long now = System.nanoTime();
            if (universe == previousUniverse && requestedFocus.equals(cached.focus) && now - updated < 250_000_000L) {
                return cached;
            }
            var level = Minecraft.getInstance().level;
            boolean inSpace = level != null && SpaceRules.isDeepSpace(level.dimension().location().toString())
                    && (boolean) api.hasPosition.invoke(null);
            Object date = inSpace ? api.renderDate.invoke(null, partialTick) : api.date.invoke(null, partialTick);
            Optional<?> root = (Optional<?>) api.byName.invoke(universe, "root");
            if (date == null || root.isEmpty()) return new Snapshot("", List.of(), null, null);
            Object rootFrame = root.get();
            Collection<?> planets = (Collection<?>) api.planets.invoke(universe);
            var bodies = new ArrayList<StarMapBody>();
            var frames = new HashMap<String, Object>();
            var nativeBodies = new HashMap<String, Object>();
            for (Object planet : planets) {
                if (bodies.size() >= ChartRules.MAX_PLANETS) break;
                Object frame = api.frame.invoke(planet);
                String name = (String) api.name.invoke(frame);
                Object parent = api.parent.invoke(frame);
                String parentName = parent == null ? "" : (String) api.name.invoke(parent);
                StarMapBody.Point position = point(api.position.invoke(planet, date, rootFrame));
                if (!position.finite()) continue;
                Object dimension = api.dimension.invoke(planet);
                ResourceLocation key = dimension == null ? null
                        : ((ResourceKey<?>) api.key.invoke(dimension)).location();
                boolean star = (boolean) api.star.invoke(api.extras.invoke(planet));
                bodies.add(new StarMapBody(name, parentName, key, star, position, List.of()));
                frames.put(name, frame);
                nativeBodies.put(name, planet);
            }
            // Native orbital frames can sit between a moon and its parent body.
            // Collapse only the display hierarchy, not native frames or coordinates.
            for (int index = 0; index < bodies.size(); index++) {
                StarMapBody body = bodies.get(index);
                Object parent = api.parent.invoke(frames.get(body.name()));
                String parentName = "";
                for (int depth = 0; parent != null && depth < 64; depth++) {
                    String name = (String) api.name.invoke(parent);
                    if (frames.containsKey(name)) { parentName = name; break; }
                    parent = api.parent.invoke(parent);
                }
                bodies.set(index, new StarMapBody(body.name(), parentName, body.dimension(), body.star(),
                        body.position(), body.orbit()));
            }
            bodies.sort(Comparator.comparing(StarMapBody::name));
            var details = new HashMap<String, BodyInfo>();
            for (StarMapBody body : bodies) {
                double distance = bodies.stream().filter(parent -> parent.name().equals(body.parent()))
                        .findFirst().map(parent -> body.position().distance(parent.position())).orElse(Double.NaN);
                details.put(body.name(), new BodyInfo((double) api.radius.invoke(nativeBodies.get(body.name())),
                        distance, period(frames.get(body.name()), frames)));
            }
            information = Map.copyOf(details);
            String focus = bodies.stream().anyMatch(body -> body.name().equals(requestedFocus))
                    ? requestedFocus : bodies.stream().filter(StarMapBody::star)
                            .max(Comparator.comparingLong(star -> bodies.stream()
                                    .filter(body -> body.parent().equals(star.name())).count()))
                            .or(() -> bodies.stream().findFirst()).map(StarMapBody::name).orElse("");
            var result = new ArrayList<StarMapBody>(bodies.size());
            int orbitBudget = 32; // Large datapacks must not stall the UI with unbounded orbit sampling.
            var members = ChartHierarchy.members(bodies, focus);
            for (StarMapBody body : bodies) {
                List<StarMapBody.Point> orbit = !body.name().equals(focus)
                        && members.contains(body.name()) && orbitBudget-- > 0
                        ? orbit(frames.get(body.name()), date, rootFrame) : List.of();
                result.add(new StarMapBody(body.name(), body.parent(), body.dimension(), body.star(), body.position(), orbit));
            }
            previousUniverse = universe;
            updated = now;
            StarMapBody.Point observer = null;
            StarMapBody.Point motion = null;
            Flight flight = null;
            if (inSpace) {
                Object received = api.received.invoke(null);
                Object shipOrbit = api.receivedOrbit.invoke(received);
                observer = point(CruiseBridge.navigationPosition(received, date, rootFrame,
                        api.orbitPosition.invoke(shipOrbit, date, rootFrame)));
                StarMapBody.Point velocity = point(CruiseBridge.navigationVelocity(received, date, rootFrame,
                        api.velocity.invoke(api.orbitPv.invoke(shipOrbit, date, rootFrame))));
                var targetVelocities = new HashMap<ResourceLocation, StarMapBody.Point>();
                for (StarMapBody body : bodies) {
                    if (body.dimension() != null) targetVelocities.put(body.dimension(), point(api.velocity.invoke(
                            api.planetPv.invoke(nativeBodies.get(body.name()), date, rootFrame))));
                }
                flight = new Flight(velocity, targetVelocities, (int) api.timescale.invoke(received),
                        CruiseBridge.readout(received, date), CruiseBridge.availability(received));
                Object cruise = CruiseBridge.cruiseVelocity(received, date, rootFrame);
                if (cruise != null) motion = point(cruise);
            }
            if (observer != null && !observer.finite()) observer = null;
            if (motion != null && !motion.finite()) motion = null;
            return cached = new Snapshot(focus, result, observer, motion, flight);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            cached = new Snapshot("", List.of(), null, null);
            MoreCosmonautics.LOGGER.warn("Chart star-map view unavailable; destination controls remain usable", error);
            return cached;
        }
    }

    private static List<StarMapBody.Point> orbit(Object frame, Object date, Object root) throws ReflectiveOperationException {
        var found = new ArrayList<Object>(1);
        api.ifOrbit.invoke(frame, (Consumer<Object>) found::add);
        if (found.isEmpty()) return List.of(); // Fixed bodies do not get fake orbit rings.
        Object orbit = found.getFirst();
        double period = (double) api.period.invoke(orbit);
        if (!Double.isFinite(period) || period <= 0) return List.of();
        Object parent = api.parent.invoke(frame);
        if (parent == null) return List.of();
        Object parentFrame = api.orekitFrame.invoke(parent);
        Object transform = api.transform.invoke(parentFrame, root, date);
        var points = new ArrayList<StarMapBody.Point>(97);
        for (int i = 0; i <= 96; i++) {
            Object sampleDate = api.shift.invoke(date, period * i / 96);
            Object local = api.orbitPosition.invoke(orbit, sampleDate, parentFrame);
            // Include the native parent's translation even when it is an intermediate
            // orbital frame rather than a rendered body. Freeze that parent at chart time.
            StarMapBody.Point point = point(api.positionTransform.invoke(transform, local));
            if (!point.finite()) return List.of();
            points.add(point);
        }
        return points;
    }

    private static double period(Object frame, Map<String, Object> bodyFrames) {
        try {
            for (int depth = 0; frame != null && depth < 64; depth++) {
                var found = new ArrayList<Object>(1);
                api.ifOrbit.invoke(frame, (Consumer<Object>) found::add);
                if (!found.isEmpty()) {
                    double seconds = (double) api.period.invoke(found.getFirst());
                    return Double.isFinite(seconds) && seconds > 0 ? seconds : Double.NaN;
                }
                frame = api.parent.invoke(frame);
                if (frame != null && bodyFrames.containsKey((String) api.name.invoke(frame))) break;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // A custom non-periodic orbit must not disable the rest of the chart.
        }
        return Double.NaN;
    }

    private static StarMapBody.Point point(Object vector) throws ReflectiveOperationException {
        return new StarMapBody.Point((double) api.x.invoke(vector), (double) api.y.invoke(vector),
                (double) api.z.invoke(vector));
    }

    private static Api resolve() throws ReflectiveOperationException {
        Class<?> handler = Class.forName("dev.devce.rocketnautics.client.DeepSpaceHandler");
        Method universe = handler.getMethod("getUniverse");
        Class<?> universeType = universe.getReturnType();
        Class<?> planet = Class.forName("dev.devce.rocketnautics.content.orbit.universe.CubePlanet");
        Method frame = planet.getMethod("frame");
        Class<?> tree = frame.getReturnType();
        Method orekit = tree.getMethod("getOrekitFrame");
        Class<?> frameType = orekit.getReturnType();
        Class<?> date = Class.forName("dev.devce.rocketnautics.shaded.orekit.time.AbsoluteDate");
        Method position = planet.getMethod("getPosition", date, frameType);
        Class<?> vector = position.getReturnType();
        Method extras = planet.getMethod("extras");
        Method dimension = planet.getMethod("linkedDimension");
        Class<?> orbit = Class.forName("dev.devce.rocketnautics.shaded.orekit.orbits.KeplerianOrbit");
        Method transform = frameType.getMethod("getStaticTransformTo", frameType, date);
        Method received = handler.getMethod("getReceivedPosition");
        Method planetPv = planet.getMethod("getPVCoordinates", date, frameType);
        Method velocity = planetPv.getReturnType().getMethod("getVelocity");
        return new Api(universe, handler.getMethod("getPredictedUniverseDate", float.class),
                universeType.getMethod("getPlanets"), universeType.getMethod("getFrameByName", String.class),
                frame, tree.getMethod("getName"), tree.getMethod("getParent"), position,
                extras, extras.getReturnType().getMethod("star"), dimension, dimension.getReturnType().getMethod("key"),
                tree.getMethod("ifOrbit", Consumer.class), orekit, orbit.getMethod("getKeplerianPeriod"),
                orbit.getMethod("getPosition", date, frameType), date.getMethod("shiftedBy", double.class),
                transform, transform.getReturnType().getMethod("transformPosition", vector),
                vector.getMethod("getX"), vector.getMethod("getY"), vector.getMethod("getZ"),
                handler.getMethod("hasReceivedPosition"), received, received.getReturnType().getMethod("getOrbit"),
                handler.getMethod("getRenderDate", float.class), planetPv,
                orbit.getMethod("getPVCoordinates", date, frameType), velocity,
                received.getReturnType().getMethod("getTimescale"), planet.getMethod("radius"));
    }

    private record Api(Method universe, Method date, Method planets, Method byName, Method frame, Method name,
                       Method parent, Method position, Method extras, Method star, Method dimension, Method key,
                       Method ifOrbit, Method orekitFrame, Method period, Method orbitPosition, Method shift,
                       Method transform, Method positionTransform, Method x, Method y, Method z,
                       Method hasPosition, Method received, Method receivedOrbit, Method renderDate,
                         Method planetPv, Method orbitPv, Method velocity, Method timescale, Method radius) {}
}
