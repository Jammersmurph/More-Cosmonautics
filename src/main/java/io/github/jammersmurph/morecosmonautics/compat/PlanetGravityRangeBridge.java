package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.PlanetGravityRange;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;

/**
 * Narrows the candidate sources for deep-space orbital gravity, on the server and
 * in matching client prediction. Uses the native synchronized universe and planet shape.
 * No world ticking, surface entity gravity, source mu, or planetary positions are changed.
 */
public final class PlanetGravityRangeBridge {
    private static volatile Api api;
    private static volatile boolean failed;

    private PlanetGravityRangeBridge() {}

    public static Collection<?> candidates(Collection<?> nativeSources, Object coordinates,
            Object frame, Object universe) {
        if (!NavigationSettings.LIMIT_PLANETARY_GRAVITY_RANGE.get() || failed) return nativeSources;
        try {
            Api methods = api;
            if (methods == null) {
                methods = resolve();
                api = methods;
            }
            Object date = methods.date.invoke(coordinates);
            Object position = methods.position.invoke(coordinates);
            boolean sphere = (boolean) methods.sphere.invoke(null);
            var selected = new ArrayList<Object>(nativeSources.size());
            for (Object source : nativeSources) {
                Object planet = methods.planet.invoke(universe, methods.id.invoke(source));
                if (planet == null || (boolean) methods.star.invoke(methods.extras.invoke(planet))) {
                    selected.add(source); // Stars/unknown sources retain native behavior.
                    continue;
                }
                Object dimension = methods.dimension.invoke(planet);
                if (dimension == null
                        || !(boolean) methods.landable.invoke(methods.transfer.invoke(dimension))) {
                    selected.add(source); // Decorative/non-landable bodies are not changed.
                    continue;
                }
                Object relative = methods.relative.invoke(source, date, position, frame);
                if (!sphere) {
                    // Native cube reentry tests against the planet's rotating body axes.
                    relative = methods.inverseRotation.invoke(methods.rotation.invoke(planet, date), relative);
                }
                if (PlanetGravityRange.contains(
                        (double) methods.x.invoke(relative), (double) methods.y.invoke(relative),
                        (double) methods.z.invoke(relative), (double) methods.radius.invoke(planet),
                        (int) methods.height.invoke(dimension), sphere)) {
                    selected.add(source);
                }
            }
            // Native ROI tests still run afterwards: this only shortens range, never extends it.
            return selected.size() == nativeSources.size() ? nativeSources : selected;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            MoreCosmonautics.LOGGER.warn(
                    "Planetary gravity range cap unavailable; retaining native gravity source selection", error);
            return nativeSources; // Never return partially filtered candidates on integration failure.
        }
    }

    private static Api resolve() throws ReflectiveOperationException {
        Class<?> universe = Class.forName("dev.devce.rocketnautics.content.orbit.universe.UniverseDefinition");
        Class<?> source = Class.forName("dev.devce.rocketnautics.content.orbit.universe.PointGravitySource");
        Class<?> coords = Class.forName("dev.devce.rocketnautics.shaded.orekit.utils.TimeStampedPVCoordinates");
        Method date = coords.getMethod("getDate");
        Method position = coords.getMethod("getPosition");
        Class<?> vector = position.getReturnType();
        Class<?> frame = Class.forName("dev.devce.rocketnautics.shaded.orekit.frames.Frame");
        Method planet = universe.getMethod("getPlanetById", int.class);
        Class<?> body = planet.getReturnType();
        Method extras = body.getMethod("extras");
        Method dimension = body.getMethod("linkedDimension");
        Method transfer = dimension.getReturnType().getMethod("allowedTransfer");
        Method rotation = body.getMethod("getRotationAtTime", date.getReturnType());
        return new Api(planet, source.getMethod("id"), extras, extras.getReturnType().getMethod("star"),
                dimension, transfer, transfer.getReturnType().getMethod("allowToDimension"),
                dimension.getReturnType().getMethod("transitionHeight"), body.getMethod("radius"),
                date, position, source.getMethod("posInMyFrame", date.getReturnType(), vector, frame),
                rotation, rotation.getReturnType().getMethod("applyInverseTo", vector),
                vector.getMethod("getX"), vector.getMethod("getY"), vector.getMethod("getZ"),
                Class.forName("dev.devce.rocketnautics.api.orbit.DeepSpaceHelper").getMethod("isSphereShape"));
    }

    private record Api(Method planet, Method id, Method extras, Method star,
                       Method dimension, Method transfer, Method landable, Method height, Method radius,
                       Method date, Method position, Method relative, Method rotation, Method inverseRotation,
                       Method x, Method y, Method z, Method sphere) {}
}
