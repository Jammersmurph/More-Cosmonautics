package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.CruiseAccess;
import io.github.jammersmurph.morecosmonautics.movement.CruiseState;
import io.github.jammersmurph.morecosmonautics.movement.PlanetGravityRange;
import io.github.jammersmurph.morecosmonautics.navigation.CruiseCourse;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationMath.Vector;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;

/** Read-only native orbital navigation plus addon-owned course/reference metadata. No motion setters. */
public final class CruiseBridge {
    private static volatile Api api;
    private static boolean resolutionFailed;

    private CruiseBridge() {}

    public record Readout(double physicalSpeed, double navigationSpeed, String anchor,
                          String target, boolean courseConflict, double courseErrorDegrees, int timescale) {}

    private static CruiseState state(Object position) {
        return ((CruiseAccess) position).morecosmonautics$cruise();
    }

    /** Resolve the departure reference for guidance only; never rebase a native orbit or clock. */
    public static void prepare(Object instance) {
        if (resolutionFailed) return;
        try {
            resolve();
            Object position = api.instancePosition.invoke(instance);
            CruiseState state = state(position);
            state.universe = api.universe.invoke(api.manager.invoke(instance));
            String previous = state.anchor;
            Object frame = api.frame.invoke(position);
            Object body = bodyByName(state.universe, (String) api.frameName.invoke(frame));
            if (landable(body)) {
                state.anchor = checkedName((String) api.frameName.invoke(frame));
            } else if (state.anchor.isEmpty() || bodyByName(state.universe, state.anchor) == null) {
                Object date = api.time.invoke(position);
                Vector here = vector(api.pvPosition.invoke(pv(position, date)));
                double closest = Double.POSITIVE_INFINITY;
                for (Object candidate : planets(state.universe)) {
                    if (!landable(candidate)) continue;
                    double distance = vector(api.planetPosition.invoke(candidate, date, frame)).subtract(here).length();
                    if (Double.isFinite(distance) && distance < closest) {
                        closest = distance;
                        state.anchor = checkedName((String) api.treeName.invoke(api.planetTree.invoke(candidate)));
                    }
                }
            }
            state.syncWanted |= !previous.equals(state.anchor);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            if (!resolutionFailed) MoreCosmonautics.LOGGER.warn(
                    "Native navigation reference unavailable; native travel is unaffected", error);
            resolutionFailed = true;
        }
    }

    /** Only course/reference changes request an ordinary native metadata sync. */
    public static void synchronize(Object instance) {
        if (api == null) return;
        try {
            CruiseState state = state(api.instancePosition.invoke(instance));
            if (state.syncWanted) {
                api.sync.invoke(instance);
                state.syncWanted = false;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Could not synchronize ship navigation metadata", error);
        }
    }

    /** Physical departure-relative velocity, transformed into the requested display frame. */
    public static Object cruiseVelocity(Object position, Object date, Object outputFrame) {
        CruiseState state = state(position);
        if (state.failed || state.universe == null) return null;
        try {
            resolve();
            Object anchor = bodyByName(state.universe, state.anchor);
            if (anchor == null) return null;
            Object frame = api.frame.invoke(position);
            Vector cruise = vector(api.velocity.invoke(pv(position, date)))
                    .subtract(vector(api.velocity.invoke(api.planetPv.invoke(anchor, date, frame))));
            return api.transformVector.invoke(api.transform.invoke(frame, outputFrame, date), nativeVector(cruise));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
            return null;
        }
    }

    public static Optional<Readout> readout(Object position, Object date) {
        CruiseState state = state(position);
        if (state.failed || state.universe == null) return Optional.empty();
        try {
            resolve();
            Object frame = api.frame.invoke(position);
            Object nativeCruise = cruiseVelocity(position, date, frame);
            if (nativeCruise == null) return Optional.empty();
            Vector cruise = vector(nativeCruise);
            double speed = cruise.length();
            int clock = (int) api.timescale.invoke(position);
            double error = Double.NaN;
            Object target = bodyForDimension(state.universe, state.courseTarget);
            if (target != null && clock != 0) {
                Vector bearing = vector(api.planetPosition.invoke(target, date, frame))
                        .subtract(vector(api.pvPosition.invoke(pv(position, date))));
                error = CruiseCourse.alignmentDegrees(bearing, cruise.multiply(Math.signum(clock)));
            }
            return Optional.of(new Readout(speed, speed * Math.abs((double) clock), state.anchor,
                    state.courseTarget, state.courseConflict, error, clock));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
            return Optional.empty();
        }
    }

    public static String shipCourse(Object position) {
        CruiseState state = state(position);
        return state.courseConflict ? "" : state.courseTarget;
    }

    /** Read-only eligibility; the optional engine/brake bridge owns any explicitly authorized motion changes. */
    public static boolean outsideProtectedRegionsAtNativeClock(Object position) {
        return motionAssistanceBlocker(position).isEmpty();
    }

    /** Empty means eligible; failures identify the actual guard instead of guessing from a missing snapshot. */
    public static String motionAssistanceBlocker(Object position) {
        CruiseState state = state(position);
        if (state.universe == null) return "native universe data unavailable";
        if (state.failed) return "navigation bridge failed; check the log";
        if (state.courseConflict) return "ship course ownership is conflicting or unknown";
        try {
            resolve();
            int clock = (int) api.timescale.invoke(position);
            if (clock != 1) return "native clock is " + clock + "x; requires 1x";
            Object date = api.time.invoke(position), frame = api.frame.invoke(position);
            Vector here = vector(api.pvPosition.invoke(pv(position, date)));
            if (!here.finite()) return "native orbital position is non-finite";
            for (Object body : planets(state.universe)) {
                double gap = protectedGap(body, date, frame, here);
                String name = (String) api.treeName.invoke(api.planetTree.invoke(body));
                if (Double.isNaN(gap)) return "invalid protection geometry for " + name;
                if (gap <= 0) return "inside the protected body envelope of " + name;
            }
            return "";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            return "native safety query failed: " + error.getClass().getSimpleName();
        }
    }

    /** Retain the existing arrival-completion envelope, without changing native transition geometry. */
    public static boolean hasArrived(Object position, String targetId) {
        CruiseState state = state(position);
        if (state.universe == null || targetId.isEmpty()) return false;
        try {
            resolve();
            Object target = bodyForDimension(state.universe, targetId);
            if (target == null) return false;
            Object date = api.time.invoke(position), frame = api.frame.invoke(position);
            Vector here = vector(api.pvPosition.invoke(pv(position, date)));
            return protectedGap(target, date, frame, here) <= 0;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            return false; // Never clear an unknown course.
        }
    }

    public static String describe(Object position) {
        CruiseState state = state(position);
        return "Travel: native orbit; no compression, automatic braking, height cap or thrust boost"
                + " | Navigation reference: " + (state.anchor.isEmpty() ? "unresolved" : state.anchor)
                + " | Ship course: " + (state.courseConflict ? "conflicting/unknown ships"
                        : state.courseTarget.isEmpty() ? "none" : state.courseTarget);
    }

    public static void save(Object instance, CompoundTag tag) {
        if (resolutionFailed) return;
        try {
            resolve();
            state(api.instancePosition.invoke(instance)).save(tag);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Could not save navigation metadata; native position data is untouched", error);
        }
    }

    public static void load(Object instance, CompoundTag tag) {
        if (resolutionFailed) return;
        try {
            resolve();
            state(api.instancePosition.invoke(instance)).load(tag);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Could not restore navigation reference", error);
        }
    }

    private static double protectedGap(Object body, Object date, Object frame, Vector here)
            throws ReflectiveOperationException {
        double radius = (double) api.radius.invoke(body);
        Object dimension = api.dimension.invoke(body);
        double transition = dimension == null ? 0 : (int) api.height.invoke(dimension);
        if (!Double.isFinite(radius) || radius <= 0 || transition < 0) throw new IllegalStateException("Invalid body envelope");
        double guard = radius + transition + PlanetGravityRange.EXTRA_RANGE;
        Vector relative = here.subtract(vector(api.planetPosition.invoke(body, date, frame)));
        if ((boolean) api.sphere.invoke(null)) return Math.max(0, relative.length() - guard);
        relative = vector(api.inverse.invoke(api.rotation.invoke(body, date), nativeVector(relative)));
        return new Vector(Math.max(0, Math.abs(relative.x()) - guard), Math.max(0, Math.abs(relative.y()) - guard),
                Math.max(0, Math.abs(relative.z()) - guard)).length();
    }

    private static Collection<?> planets(Object universe) throws ReflectiveOperationException {
        return (Collection<?>) api.planets.invoke(universe);
    }

    private static Object bodyByName(Object universe, String name) throws ReflectiveOperationException {
        OptionalInt id = (OptionalInt) api.frameId.invoke(universe, name);
        return id.isPresent() ? api.planet.invoke(universe, id.getAsInt()) : null;
    }

    private static Object bodyForDimension(Object universe, String target) throws ReflectiveOperationException {
        if (target.isEmpty()) return null;
        for (Object body : planets(universe)) {
            Object dimension = api.dimension.invoke(body);
            if (dimension != null && ((ResourceKey<?>) api.dimensionKey.invoke(dimension))
                    .location().toString().equals(target)) return body;
        }
        return null;
    }

    private static boolean landable(Object body) throws ReflectiveOperationException {
        if (body == null || (boolean) api.star.invoke(api.extras.invoke(body))) return false;
        Object dimension = api.dimension.invoke(body);
        return dimension != null && (boolean) api.landable.invoke(api.transfer.invoke(dimension));
    }

    private static Object pv(Object position, Object date) throws ReflectiveOperationException {
        return api.orbitPv.invoke(api.orbit.invoke(position), date, api.frame.invoke(position));
    }

    private static Vector vector(Object value) throws ReflectiveOperationException {
        return new Vector((double) api.x.invoke(value), (double) api.y.invoke(value), (double) api.z.invoke(value));
    }

    private static Object nativeVector(Vector value) throws ReflectiveOperationException {
        return api.vector.newInstance(value.x(), value.y(), value.z());
    }

    private static String checkedName(String name) {
        if (name.length() > 256) throw new IllegalStateException("Navigation reference exceeds packet limit");
        return name;
    }

    private static void fail(Object position, Throwable error) {
        CruiseState state = state(position);
        if (!state.failed) MoreCosmonautics.LOGGER.warn("Navigation readout unavailable; native travel is unaffected", error);
        state.failed = true;
    }

    private static void resolve() throws ReflectiveOperationException {
        if (api != null) return;
        Class<?> instance = type("content.orbit.DeepSpaceInstance");
        Method instancePosition = instance.getMethod("getPosition"), manager = instance.getMethod("getManager");
        Class<?> position = instancePosition.getReturnType();
        Method universe = manager.getReturnType().getMethod("getUniverse");
        Class<?> definition = universe.getReturnType();
        Method planet = definition.getMethod("getPlanetById", int.class);
        Class<?> body = planet.getReturnType();
        Method frame = position.getMethod("getFrame"), time = position.getMethod("getLocalUniverseTime");
        Class<?> frameType = frame.getReturnType(), date = time.getReturnType();
        Method orbit = position.getMethod("getOrbit");
        Method orbitPv = orbit.getReturnType().getMethod("getPVCoordinates", date, frameType);
        Class<?> coords = orbitPv.getReturnType();
        Method pvPosition = coords.getMethod("getPosition"), velocity = coords.getMethod("getVelocity");
        Class<?> vector = pvPosition.getReturnType();
        Method dimension = body.getMethod("linkedDimension"), extras = body.getMethod("extras");
        Method transfer = dimension.getReturnType().getMethod("allowedTransfer"), tree = body.getMethod("frame");
        Method rotation = body.getMethod("getRotationAtTime", date);
        Method transform = frameType.getMethod("getStaticTransformTo", frameType, date);
        api = new Api(instancePosition, manager, universe, instance.getMethod("forceClientSync"),
                position.getMethod("getTimescale"), time, frame, frameType.getMethod("getName"),
                orbit, orbitPv, pvPosition, velocity, definition.getMethod("getPlanets"), planet,
                definition.getMethod("getIDByFrameName", String.class), body.getMethod("getPosition", date, frameType),
                body.getMethod("getPVCoordinates", date, frameType), dimension,
                dimension.getReturnType().getMethod("transitionHeight"), extras, extras.getReturnType().getMethod("star"),
                body.getMethod("radius"), tree, tree.getReturnType().getMethod("getName"), transfer,
                transfer.getReturnType().getMethod("allowToDimension"), rotation,
                rotation.getReturnType().getMethod("applyInverseTo", vector),
                type("api.orbit.DeepSpaceHelper").getMethod("isSphereShape"), transform,
                transform.getReturnType().getMethod("transformVector", vector),
                vector.getConstructor(double.class, double.class, double.class),
                vector.getMethod("getX"), vector.getMethod("getY"), vector.getMethod("getZ"),
                dimension.getReturnType().getMethod("key"));
    }

    private static Class<?> type(String suffix) throws ClassNotFoundException {
        return Class.forName("dev.devce.rocketnautics." + suffix, false, CruiseBridge.class.getClassLoader());
    }

    private record Api(Method instancePosition, Method manager, Method universe, Method sync,
                       Method timescale, Method time, Method frame, Method frameName,
                       Method orbit, Method orbitPv, Method pvPosition, Method velocity,
                       Method planets, Method planet, Method frameId, Method planetPosition, Method planetPv,
                       Method dimension, Method height, Method extras, Method star, Method radius,
                       Method planetTree, Method treeName, Method transfer, Method landable,
                       Method rotation, Method inverse, Method sphere, Method transform, Method transformVector,
                       Constructor<?> vector, Method x, Method y, Method z, Method dimensionKey) {}
}
