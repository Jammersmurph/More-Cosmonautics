package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.CruiseAccess;
import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric;
import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import io.github.jammersmurph.morecosmonautics.movement.CruiseState;
import io.github.jammersmurph.morecosmonautics.movement.PlanetGravityRange;
import io.github.jammersmurph.morecosmonautics.movement.OrbitalHeightBand;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationReadout;
import io.github.jammersmurph.morecosmonautics.navigation.CruiseCourse;
import net.minecraft.resources.ResourceKey;
import io.github.jammersmurph.morecosmonautics.movement.OffCourseBrake;

/** Optional native API bridge for a bounded travel metric, not orbital time acceleration. */
public final class CruiseBridge {
    private static volatile Api api;
    private static volatile boolean resolutionFailed;

    private CruiseBridge() {}

    public record Readout(double physicalSpeed, double navigationSpeed, double activeFactor, String anchor,
                          String reason, String body, String target, double courseErrorDegrees) {
        public Readout(double physicalSpeed, double navigationSpeed, double activeFactor, String anchor,
                String reason, String body, String target) {
            this(physicalSpeed, navigationSpeed, activeFactor, anchor, reason, body, target, Double.NaN);
        }
    }
    private record Step(Vector extra, double physicalSpeed, double factor, String reason, String body) {}
    private record Guard(double entry, String body) {}

    private static CruiseState state(Object position) {
        return ((CruiseAccess) position).morecosmonautics$cruise();
    }

    /** Sample before native pending ship physics; does not change forces, clocks or coordinates. */
    public static void captureImpulseBaseline(Object instance) {
        if (resolutionFailed) return;
        try {
            resolve();
            Object position = api.instancePosition.invoke(instance);
            CruiseState state = state(position);
            if (state.impulseTraceFailed) return;
            state.impulseBaselineOrbit = api.orbit.invoke(position);
            state.impulseBaselineDate = api.time.invoke(position);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            // The normal prepare hook owns API failure handling. Diagnostics never disable travel.
        }
    }

    private static void observeNativeImpulse(Object position) {
        CruiseState state = state(position);
        if (state.impulseTraceFailed || state.impulseBaselineOrbit == null) return;
        try {
            if (state.impulseBaselineOrbit == api.orbit.invoke(position)) return;
            Object date = state.impulseBaselineDate;
            Object frame = api.frame.invoke(position);
            // Compare at the SAME date and in the SAME frame, even if native init
            // changed gravity frames while consuming the pending impulse.
            Vector before = vector(api.velocity.invoke(
                    api.orbitPv.invoke(state.impulseBaselineOrbit, date, frame)));
            Vector after = vector(api.velocity.invoke(pv(position, date)));
            Vector delta = after.subtract(before);
            if (delta.finite() && delta.length() > 1e-9) {
                state.lastOrbitalImpulse = delta;
                state.lastOrbitalImpulseTicks = (long) api.ticks.invoke(position);
                state.lastOrbitalImpulseFrame = (String) api.frameName.invoke(frame);
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            state.impulseTraceFailed = true;
            MoreCosmonautics.LOGGER.warn("Native ship-to-orbit impulse diagnostic unavailable", error);
        } finally {
            state.impulseBaselineOrbit = state.impulseBaselineDate = null;
        }
    }

    public static void prepare(Object instance, int configured, double offCourseLimit) {
        prepare(instance, configured, offCourseLimit, 0);
    }

    public static void prepare(Object instance, int configured, double offCourseLimit, double heightLimit) {
        if (api == null && resolutionFailed) return;
        try {
            resolve();
            Object position = api.instancePosition.invoke(instance);
            observeNativeImpulse(position);
            CruiseState state = state(position);
            state.serverOwned = true;
            state.offCourseSpeedLimit = state.loadedShips > 0 && Double.isFinite(offCourseLimit)
                    ? Math.max(0, Math.min(OffCourseBrake.MAX_CONFIGURED_LIMIT, offCourseLimit)) : 0;
            double previousHeight = state.heightLimit;
            state.heightLimit = state.loadedShips > 0 && Double.isFinite(heightLimit)
                    ? Math.max(0, Math.min(OrbitalHeightBand.MAX_LIMIT, heightLimit)) : 0;
            boolean wasEnabled = state.enabled;
            state.factor = CruiseMetric.clamp(configured);
            state.enabled = !state.failed && state.factor > 1 && (int) api.timescale.invoke(position) == 1;
            state.syncWanted = state.syncWanted || wasEnabled || state.enabled || state.heightLimit > 0 || previousHeight != state.heightLimit;
            state.universe = api.universe.invoke(api.manager.invoke(instance));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            if (api == null) {
                if (!resolutionFailed) MoreCosmonautics.LOGGER.warn(
                        "Cannot resolve distance compression API; native orbital propagation retained", error);
                resolutionFailed = true;
            } else {
                try { fail(api.instancePosition.invoke(instance), error); }
                catch (ReflectiveOperationException ignored) {
                    resolutionFailed = true;
                }
            }
        }
    }

    public static void before(Object position, Object universe) {
        CruiseState state = state(position);
        state.universe = universe;
        state.appliedFactor = 1;
        state.heightSampled = false;
        if ((!state.enabled && !(state.serverOwned && (state.offCourseSpeedLimit > 0 || state.heightLimit > 0))) || state.failed) return;
        try {
            resolve();
            state.beforeTicks = (long) api.ticks.invoke(position);
            Object frame = api.frame.invoke(position);
            Object body = bodyForFrame(universe, frame);
            if (landable(body)) {
                state.anchor = checkedName((String) api.frameName.invoke(frame));
            } else if (state.anchor.isEmpty() || bodyByName(universe, state.anchor) == null) {
                // Existing saves have no anchor. Choose once, without moving their saved coordinates.
                Object date = api.time.invoke(position);
                Object pv = pv(position, date);
                Vector here = vector(api.pvPosition.invoke(pv));
                double closest = Double.POSITIVE_INFINITY;
                for (Object candidate : planets(universe)) {
                    if (!landable(candidate)) continue;
                    double distance = vector(api.planetPosition.invoke(candidate, date, frame)).subtract(here).length();
                    if (Double.isFinite(distance) && distance < closest) {
                        closest = distance;
                        state.anchor = checkedName((String) api.treeName.invoke(api.planetTree.invoke(candidate)));
                    }
                }
            }
            if (state.serverOwned) {
                limitOffCourseShip(position);
                if (heightEligible(position)) {
                    Object date = api.time.invoke(position);
                    Vector here = vector(api.pvPosition.invoke(pv(position, date)));
                    if (guard(position, date, here, Vector.ZERO).entry == 1) {
                        state.heightBefore = rootPosition(position, date).y();
                        state.heightSampled = true;
                        limitHeight(position);
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
        }
    }

    /** Runs only on server-owned native ship instances, before orbital propagation. */
    private static void limitOffCourseShip(Object position) throws ReflectiveOperationException {
        CruiseState state = state(position);
        if (state.offCourseSpeedLimit <= 0 || state.loadedShips <= 0 || state.courseConflict
                || state.courseTarget.isEmpty() || (int) api.timescale.invoke(position) != 1) return;
        Object target = bodyForDimension(state.universe, state.courseTarget);
        Object anchor = bodyByName(state.universe, state.anchor);
        if (target == null || anchor == null) return;
        Object date = api.time.invoke(position), frame = api.frame.invoke(position), current = pv(position, date);
        Vector here = vector(api.pvPosition.invoke(current));
        if (guard(position, date, here, Vector.ZERO).entry == 0) return;
        Vector background = vector(api.velocity.invoke(api.planetPv.invoke(anchor, date, frame)));
        Vector cruise = vector(api.velocity.invoke(current)).subtract(background);
        Vector bearing = vector(api.planetPosition.invoke(target, date, frame)).subtract(here);
        double error = CruiseCourse.alignmentDegrees(courseVector(position, date, bearing), courseVector(position, date, cruise));
        if (!OffCourseBrake.offCourse(error)) return;
        Vector limited = OffCourseBrake.limit(cruise, state.offCourseSpeedLimit);
        if (limited.equals(cruise)) return;
        Object coordinates = api.coordinates.newInstance(date, nativeVector(here), nativeVector(background.add(limited)));
        api.init.invoke(position, state.universe, frame, coordinates); // Same place/date; only explicit braking.
        state.syncWanted = true;
    }

    public static void after(Object position) {
        CruiseState state = state(position);
        if ((!state.enabled && !state.heightSampled) || state.failed) return;
        try {
            double seconds = ((long) api.ticks.invoke(position) - state.beforeTicks) / 20.0;
            if (seconds <= 0 || seconds > 1000) return;
            Object date = api.time.invoke(position);
            if (state.serverOwned && state.heightSampled) limitHeight(position);
            if (state.enabled) {
                Step step = step(position, date, seconds);
                state.appliedFactor = step.factor;
                if (step.extra.length() >= 1e-9) {
                    Object current = pv(position, date);
                    Vector destination = vector(api.pvPosition.invoke(current)).add(step.extra);
                    Object physicalVelocity = api.velocity.invoke(current);
                    Object coordinates = api.coordinates.newInstance(date, nativeVector(destination), physicalVelocity);
                    // Rebase at the SAME date and preserve physical velocity. Native init chooses the frame.
                    api.init.invoke(position, state.universe, api.frame.invoke(position), coordinates);
                }
            }
            if (state.serverOwned && state.heightSampled) limitHeight(position);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
        }
    }

    private static boolean heightEligible(Object position) throws ReflectiveOperationException {
        CruiseState state = state(position);
        return state.heightLimit > 0 && !state.failed && state.universe != null
                && (int) api.timescale.invoke(position) == 1;
    }

    private static Object rootFrame(Object position) throws ReflectiveOperationException {
        return ((Optional<?>) api.frameByName.invoke(state(position).universe, "root")).orElseThrow();
    }

    private static Vector rootPosition(Object position, Object date) throws ReflectiveOperationException {
        return vector(api.pvPosition.invoke(api.orbitPv.invoke(api.orbit.invoke(position), date, rootFrame(position))));
    }

    private static Vector transformVector(Object from, Object to, Object date, Vector value)
            throws ReflectiveOperationException {
        return vector(api.transformVector.invoke(api.transform.invoke(from, to, date), nativeVector(value)));
    }

    /** Live planet heights keep inclined/fixed custom destinations inside the navigable band. */
    private static OrbitalHeightBand heightBand(Object position, Object date) throws ReflectiveOperationException {
        CruiseState state = state(position);
        OrbitalHeightBand band = new OrbitalHeightBand(-state.heightLimit, state.heightLimit);
        Object root = rootFrame(position);
        boolean sphere = (boolean) api.sphere.invoke(null);
        for (Object body : planets(state.universe)) {
            if (!landable(body)) continue;
            double envelope = (double) api.radius.invoke(body) + (int) api.height.invoke(api.dimension.invoke(body))
                    + PlanetGravityRange.EXTRA_RANGE;
            if (!sphere) envelope *= Math.sqrt(3); // Conservative bound for any cube orientation.
            band = band.include(vector(api.planetPosition.invoke(body, date, root)).y(),
                    Math.max(state.heightLimit, envelope));
        }
        return band;
    }

    /** Server-only hard stop; existing out-of-band positions can move inward, never snap to the band. */
    private static void limitHeight(Object position) throws ReflectiveOperationException {
        if (!heightEligible(position)) return;
        CruiseState state = state(position);
        Object date = api.time.invoke(position), frame = api.frame.invoke(position), root = rootFrame(position);
        Vector local = vector(api.pvPosition.invoke(pv(position, date)));
        if (guard(position, date, local, Vector.ZERO).entry == 0) return;
        Object current = api.orbitPv.invoke(api.orbit.invoke(position), date, root);
        Vector here = vector(api.pvPosition.invoke(current)), speed = vector(api.velocity.invoke(current));
        OrbitalHeightBand band = heightBand(position, date);
        double y = band.constrain(state.heightBefore, here.y());
        Vector correction = transformVector(root, frame, date, new Vector(0, y - here.y(), 0));
        // Never let boundary correction cross a protected body; that flight remains native.
        if (guard(position, date, local, correction).entry < 1) return;
        double vy = band.velocity(y, speed.y());
        if (y == here.y() && vy == speed.y()) return;
        Object coordinates = api.coordinates.newInstance(date, nativeVector(new Vector(here.x(), y, here.z())),
                nativeVector(new Vector(speed.x(), vy, speed.z())));
        api.init.invoke(position, state.universe, root, coordinates);
        state.syncWanted = true;
    }

    /** Native packets at tick cadence prevent one-second visual jumps during compressed travel. */
    public static void synchronize(Object instance) {
        try {
            if (api == null) return;
            CruiseState state = state(api.instancePosition.invoke(instance));
            if (state.syncWanted) {
                api.sync.invoke(instance);
                state.syncWanted = false;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Could not synchronize distance-compressed position", error);
        }
    }

    public static Object extrapolate(Object position, Object date, Object original) {
        CruiseState state = state(position);
        if ((!state.enabled && state.heightLimit <= 0) || state.failed || state.universe == null) return original;
        try {
            resolve();
            double elapsed = (double) api.duration.invoke(date, api.time.invoke(position));
            if (elapsed <= 0) return original;
            Vector extra = predictionExtra(position, date, Math.min(0.25, elapsed));
            return extra.length() == 0 ? original : nativeVector(vector(original).add(extra));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
            return original;
        }
    }

    public static Object navigationPosition(Object position, Object date, Object outputFrame, Object original) {
        CruiseState state = state(position);
        if ((!state.enabled && state.heightLimit <= 0) || state.failed || state.universe == null) return original;
        try {
            resolve();
            double elapsed = (double) api.duration.invoke(date, api.time.invoke(position));
            if (elapsed <= 0) return original;
            Vector correction = predictionExtra(position, date, Math.min(0.25, elapsed));
            if (correction.length() == 0) return original;
            Vector extra = transformVector(api.frame.invoke(position), outputFrame, date, correction);
            return nativeVector(vector(original).add(extra));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
            return original;
        }
    }

    private static Vector predictionExtra(Object position, Object date, double seconds) throws ReflectiveOperationException {
        Vector extra = state(position).enabled ? step(position, date, seconds).extra : Vector.ZERO;
        if (!heightEligible(position)) return extra;
        Object baselineDate = api.time.invoke(position), frame = api.frame.invoke(position), root = rootFrame(position);
        Vector baselineLocal = vector(api.pvPosition.invoke(pv(position, baselineDate)));
        Vector local = vector(api.pvPosition.invoke(pv(position, date)));
        if (guard(position, baselineDate, baselineLocal, Vector.ZERO).entry == 0
                || guard(position, date, local, Vector.ZERO).entry == 0) return extra;
        double start = rootPosition(position, baselineDate).y();
        double destination = rootPosition(position, date).y()
                + transformVector(frame, root, date, extra).y();
        double correction = heightBand(position, date).constrain(start, destination) - destination;
        if (correction == 0) return extra;
        Vector adjusted = extra.add(transformVector(root, frame, date, new Vector(0, correction, 0)));
        // Protect the replacement path as well as the original compressed path.
        Guard guard = guard(position, date, local, adjusted);
        return guard.entry < 1 ? extra : adjusted;
    }

    /** Add the mapped derivative to a native velocity already expressed in the renderer's frame. */
    public static Object navigationVelocity(Object position, Object date, Object outputFrame, Object original) {
        CruiseState state = state(position);
        if (!state.enabled || state.failed || state.universe == null) return original;
        try {
            resolve();
            Step step = step(position, date, 0.05);
            if (step.extra.length() == 0) return original;
            Object transform = api.transform.invoke(api.frame.invoke(position), outputFrame, date);
            Vector delta = vector(api.transformVector.invoke(transform, nativeVector(step.extra.multiply(20))));
            return nativeVector(vector(original).add(delta));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
            return original;
        }
    }

    /** The arrow and boost use this same departure-relative cruise direction, in any map focus. */
    public static Object cruiseVelocity(Object position, Object date, Object outputFrame) {
        CruiseState state = state(position);
        if (state.failed || state.universe == null) return null;
        try {
            resolve();
            Object anchor = bodyByName(state.universe, state.anchor);
            if (anchor == null) return null;
            Object frame = api.frame.invoke(position);
            Vector cruise = vector(api.velocity.invoke(pv(position, date))).subtract(
                    vector(api.velocity.invoke(api.planetPv.invoke(anchor, date, frame))));
            if (state.enabled) cruise = cruise.add(step(position, date, 0.05).extra.multiply(20));
            Object transform = api.transform.invoke(frame, outputFrame, date);
            return api.transformVector.invoke(transform, nativeVector(cruise));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
            return null;
        }
    }

    public static Optional<Readout> readout(Object position, Object date) {
        CruiseState state = state(position);
        if (!state.enabled || state.failed || state.universe == null) return Optional.empty();
        try {
            resolve();
            Step step = step(position, date, 0.05);
            double error = Double.NaN;
            Object target = bodyForDimension(state.universe, state.courseTarget);
            Object anchor = bodyByName(state.universe, state.anchor);
            if (target != null && anchor != null) {
                Object frame = api.frame.invoke(position);
                Object current = pv(position, date);
                Vector toTarget = vector(api.planetPosition.invoke(target, date, frame))
                        .subtract(vector(api.pvPosition.invoke(current)));
                Vector cruise = vector(api.velocity.invoke(current))
                        .subtract(vector(api.velocity.invoke(api.planetPv.invoke(anchor, date, frame))));
                error = CruiseCourse.alignmentDegrees(courseVector(position, date, toTarget), courseVector(position, date, cruise));
            }
            return Optional.of(new Readout(step.physicalSpeed, step.physicalSpeed * step.factor,
                    step.factor, state.anchor, step.reason, step.body, state.courseTarget, error));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
            return Optional.empty();
        }
    }

    public static String availability(Object position) {
        CruiseState state = state(position);
        return state.failed ? "failed" : state.enabled ? "active" : "inactive";
    }

    public static String shipCourse(Object position) {
        CruiseState state = state(position);
        return state.courseConflict ? "" : state.courseTarget;
    }

    /** Arrival is the existing target protection envelope, never a new reentry/atmosphere boundary. */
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
            // A read-only completion check must not disable native travel or clear an unknown course.
            return false;
        }
    }

    /** Geometric eligibility also works from rest; never requires existing cruise velocity. */
    public static boolean allowsImmediateShipHandoff(Object position) {
        CruiseState state = state(position);
        if (!state.enabled || state.failed || state.universe == null || state.courseConflict) return false;
        try {
            resolve();
            if ((int) api.timescale.invoke(position) != 1) return false;
            if (!state.courseTarget.isEmpty() && bodyForDimension(state.universe, state.courseTarget) == null) return false;
            Object date = api.time.invoke(position);
            return guard(position, date, vector(api.pvPosition.invoke(pv(position, date))), Vector.ZERO).entry == 1;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            fail(position, error);
            return false;
        }
    }

    public static String describe(Object position) {
        CruiseState state = state(position);
        String height = " | Orbital height boundary: " + (state.heightLimit > 0
                ? "+/-" + NavigationReadout.distance(state.heightLimit) + " (auto-widens for planets)"
                : "disabled/no loaded ship");
        if (state.failed) return "Distance compression: unavailable (native fallback)";
        if (!state.enabled) return "Distance compression: inactive (disabled or manual non-1 clock)" + height;
        return "Distance compression: configured " + state.factor + "x | Last step "
                + String.format(Locale.ROOT, "%.2f", state.appliedFactor) + "x | Reference: "
                + (state.anchor.isEmpty() ? "unresolved" : state.anchor)
                + " | Ship course: " + (state.courseConflict ? "conflict/unknown occupants (native scale)"
                        : state.courseTarget.isEmpty() ? "none (native scale)" : state.courseTarget)
                + " | Off-course ship brake: " + state.offCourseSpeedLimit + " m/s beyond "
                + OffCourseBrake.MAX_ERROR_DEGREES + " degrees (no target: unlimited)"
                + height;
    }

    public static String describeNativeImpulse(Object position) {
        CruiseState state = state(position);
        if (state.impulseTraceFailed) return "Native ship-to-orbit impulse: diagnostic unavailable";
        String delivered = state.lastOrbitalImpulseTicks == Long.MIN_VALUE ? "none observed this session"
                : components(state.lastOrbitalImpulse) + " m/s in " + state.lastOrbitalImpulseFrame
                        + " axes | " + NavigationReadout.duration(Math.max(0,
                        (ticksForDiagnostic(position) - state.lastOrbitalImpulseTicks) / 20.0)) + " simulation time ago";
        String frame = "unavailable";
        String cruise = "unavailable";
        try {
            resolve();
            frame = (String) api.frameName.invoke(api.frame.invoke(position));
            Object anchor = bodyByName(state.universe, state.anchor);
            if (anchor != null) {
                Object date = api.time.invoke(position);
                Vector velocity = vector(api.velocity.invoke(pv(position, date)));
                Vector background = vector(api.velocity.invoke(api.planetPv.invoke(anchor, date, api.frame.invoke(position))));
                cruise = components(velocity.subtract(background)) + " m/s";
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            // A read-only diagnostic must not interrupt commands or change compression.
        }
        return "Last native ship-to-orbit velocity change (x,y,z): " + delivered
                + " | Physical cruise relative to " + (state.anchor.isEmpty() ? "unresolved reference" : state.anchor)
                + " (" + frame + " axes): " + cruise
                + " | Local ship motion is separate; no steering/damping added";
    }

    private static long ticksForDiagnostic(Object position) {
        try { return (long) api.ticks.invoke(position); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { return 0; }
    }

    private static String components(Vector v) {
        return String.format(Locale.ROOT, "(%.3f, %.3f, %.3f)", v.x(), v.y(), v.z());
    }

    public static void save(Object instance, CompoundTag tag) {
        if (resolutionFailed) return;
        try {
            resolve();
            state(api.instancePosition.invoke(instance)).save(tag);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Could not save cruise anchor; native position data remains intact", error);
        }
    }

    public static void load(Object instance, CompoundTag tag) {
        if (resolutionFailed) return;
        try {
            resolve();
            state(api.instancePosition.invoke(instance)).load(tag);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            MoreCosmonautics.LOGGER.warn("Could not restore cruise anchor; it will be resolved on the next tick", error);
        }
    }

    private static Step step(Object position, Object date, double seconds) throws ReflectiveOperationException {
        CruiseState state = state(position);
        Object frame = api.frame.invoke(position);
        Object current = pv(position, date);
        Object anchor = bodyByName(state.universe, state.anchor);
        if (anchor == null) return new Step(Vector.ZERO, 0, 1, "no_reference", "");
        Vector velocity = vector(api.velocity.invoke(current));
        Vector background = vector(api.velocity.invoke(api.planetPv.invoke(anchor, date, frame)));
        double speed = velocity.subtract(background).length();
        if (state.courseConflict) return new Step(Vector.ZERO, speed, 1, "course_conflict", "");
        if (state.courseTarget.isEmpty()) return new Step(Vector.ZERO, speed, 1, "no_course", "");
        // Eligibility is geometric, NOT the controlling body's type. Non-landable gas
        // giants retain huge native gravity frames, including otherwise empty cruise space.
        // All body/reentry envelopes below remain protected regardless of the current frame.
        Vector start = vector(api.pvPosition.invoke(current));
        Object target = bodyForDimension(state.universe, state.courseTarget);
        if (target == null) return new Step(Vector.ZERO, speed, 1, "target_unavailable", state.courseTarget);
        Vector toTarget = vector(api.planetPosition.invoke(target, date, frame)).subtract(start);
        Vector cruise = velocity.subtract(background);
        Vector chartBearing = courseVector(position, date, toTarget), chartCruise = courseVector(position, date, cruise);
        double alignment = CruiseCourse.alignmentWeight(chartBearing, chartCruise);
        double courseError = CruiseCourse.alignmentDegrees(chartBearing, chartCruise);
        // The precision cone gates boost even when the optional physical braking cap is disabled.
        double brakeTransition = OffCourseBrake.boostWeight(courseError);
        double approach = CruiseMetric.approachWeight(protectedGap(target, date, frame, start));
        Vector extra = CruiseMetric.extra(velocity, background, seconds, state.factor).multiply(alignment * approach * brakeTransition);
        boolean heightClipped = false;
        if (heightEligible(position)) {
            Object root = rootFrame(position);
            double y = rootPosition(position, date).y();
            Vector rootExtra = transformVector(frame, root, date, extra);
            double limitedY = heightBand(position, date).constrain(y, y + rootExtra.y()) - y;
            if (Math.abs(limitedY - rootExtra.y()) > 1e-8) {
                extra = transformVector(root, frame, date, new Vector(rootExtra.x(), limitedY, rootExtra.z()));
                heightClipped = true;
            }
        }
        Guard guard = guard(position, date, start, extra);
        if (guard.entry == 0) return new Step(Vector.ZERO, speed, 1, "near_body", guard.body);
        if (state.offCourseSpeedLimit > 0 && brakeTransition <= 0) {
            return new Step(Vector.ZERO, speed, 1, "off_course_limit",
                    (String) api.treeName.invoke(api.planetTree.invoke(target)));
        }
        Vector clipped = CruiseMetric.clip(extra, guard.entry);
        if (!CruiseCourse.onCourse(chartBearing, chartCruise)) {
            return new Step(Vector.ZERO, speed, 1, "off_course",
                    (String) api.treeName.invoke(api.planetTree.invoke(target)));
        }
        if (extra.length() == 0) return new Step(Vector.ZERO, speed, 1, heightClipped ? "height_limit" : "stationary", "");
        double active = speed > 1e-9 ? 1 + clipped.length() / (seconds * speed) : 1;
        return new Step(clipped, speed, Math.min(state.factor, active),
                guard.entry < 1 || approach < 1 ? "approach" : heightClipped ? "height_limit" : brakeTransition < 1 ? "course_transition"
                        : alignment < 1 - 1e-9 ? "alignment" : "active",
                guard.entry < 1 ? guard.body : approach < 1
                        ? (String) api.treeName.invoke(api.planetTree.invoke(target)) : "");
    }

    private static Vector courseVector(Object position, Object date, Vector value) throws ReflectiveOperationException {
        Optional<?> root = (Optional<?>) api.frameByName.invoke(state(position).universe, "root");
        if (root.isEmpty()) throw new IllegalStateException("Missing chart reference frame");
        Object transform = api.transform.invoke(api.frame.invoke(position), root.get(), date);
        return vector(api.transformVector.invoke(transform, nativeVector(value)));
    }

    private static double protectedGap(Object body, Object date, Object frame, Vector here)
            throws ReflectiveOperationException {
        double radius = (double) api.radius.invoke(body);
        Object dimension = api.dimension.invoke(body);
        double transition = dimension == null ? 0 : (int) api.height.invoke(dimension);
        if (!Double.isFinite(radius) || radius <= 0 || transition < 0) {
            throw new IllegalStateException("Invalid target protection envelope");
        }
        double guard = radius + transition + PlanetGravityRange.EXTRA_RANGE;
        Vector relative = here.subtract(vector(api.planetPosition.invoke(body, date, frame)));
        if ((boolean) api.sphere.invoke(null)) return Math.max(0, relative.length() - guard);
        relative = vector(api.inverse.invoke(api.rotation.invoke(body, date), nativeVector(relative)));
        return new Vector(Math.max(0, Math.abs(relative.x()) - guard), Math.max(0, Math.abs(relative.y()) - guard),
                Math.max(0, Math.abs(relative.z()) - guard)).length();
    }
    private static Guard guard(Object position, Object date, Vector start, Vector delta)
            throws ReflectiveOperationException {
        CruiseState state = state(position);
        Object frame = api.frame.invoke(position);
        boolean sphere = (boolean) api.sphere.invoke(null);
        double entry = 1;
        String limitingBody = "";
        for (Object obstacle : planets(state.universe)) {
            double radius = (double) api.radius.invoke(obstacle);
            Object dimension = api.dimension.invoke(obstacle);
            double transition = dimension == null ? 0 : (int) api.height.invoke(dimension);
            if (!Double.isFinite(radius) || radius <= 0 || transition < 0) {
                throw new IllegalStateException("Invalid celestial protection envelope");
            }
            double guard = radius + transition + PlanetGravityRange.EXTRA_RANGE;
            Vector relative = start.subtract(vector(api.planetPosition.invoke(obstacle, date, frame)));
            Vector direction = delta;
            if (!sphere) {
                Object rotation = api.rotation.invoke(obstacle, date);
                relative = vector(api.inverse.invoke(rotation, nativeVector(relative)));
                direction = vector(api.inverse.invoke(rotation, nativeVector(delta)));
            }
            double contact = sphere ? CruiseMetric.sphereEntry(relative, direction, guard)
                    : CruiseMetric.boxEntry(relative, direction, guard);
            if (contact < entry) {
                entry = contact;
                limitingBody = (String) api.treeName.invoke(api.planetTree.invoke(obstacle));
            }
            if (entry == 0) break;
        }
        return new Guard(entry, limitingBody);
    }

    private static Collection<?> planets(Object universe) throws ReflectiveOperationException {
        return (Collection<?>) api.planets.invoke(universe);
    }

    private static Object bodyForFrame(Object universe, Object frame) throws ReflectiveOperationException {
        return bodyByName(universe, (String) api.frameName.invoke(frame));
    }

    private static Object bodyByName(Object universe, String name) throws ReflectiveOperationException {
        OptionalInt id = (OptionalInt) api.frameId.invoke(universe, name);
        return id.isPresent() ? api.planet.invoke(universe, id.getAsInt()) : null;
    }

    private static Object bodyForDimension(Object universe, String target) throws ReflectiveOperationException {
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

    private static Vector vector(Object v) throws ReflectiveOperationException {
        return new Vector((double) api.x.invoke(v), (double) api.y.invoke(v), (double) api.z.invoke(v));
    }

    private static Object nativeVector(Vector v) throws ReflectiveOperationException {
        return api.vector.newInstance(v.x(), v.y(), v.z());
    }

    private static String checkedName(String name) {
        if (name.length() > 256) throw new IllegalStateException("Cruise reference name exceeds packet limit");
        return name;
    }

    private static void fail(Object position, Throwable error) {
        CruiseState state = state(position);
        if (!state.failed) MoreCosmonautics.LOGGER.warn(
                "Distance compression unavailable for this position; retaining native movement", error);
        state.failed = true;
        state.enabled = false;
        state.appliedFactor = 1;
        state.syncWanted = true;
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
                position.getMethod("getTimescale"), position.getMethod("getLocalUniverseTicks"), time, frame,
                frameType.getMethod("getName"), orbit, orbitPv, pvPosition, velocity,
                definition.getMethod("getPlanets"), planet, definition.getMethod("getIDByFrameName", String.class),
                body.getMethod("getPosition", date, frameType), body.getMethod("getPVCoordinates", date, frameType),
                dimension, dimension.getReturnType().getMethod("transitionHeight"), extras,
                extras.getReturnType().getMethod("star"), body.getMethod("radius"), tree,
                tree.getReturnType().getMethod("getName"), transfer, transfer.getReturnType().getMethod("allowToDimension"),
                rotation, rotation.getReturnType().getMethod("applyInverseTo", vector),
                type("api.orbit.DeepSpaceHelper").getMethod("isSphereShape"), transform,
                transform.getReturnType().getMethod("transformVector", vector), date.getMethod("durationFrom", date),
                position.getMethod("init", definition, frameType, coords),
                vector.getConstructor(double.class, double.class, double.class),
                coords.getConstructor(date, vector, vector), vector.getMethod("getX"),
                vector.getMethod("getY"), vector.getMethod("getZ"),
                dimension.getReturnType().getMethod("key"), definition.getMethod("getFrameByName", String.class));
    }

    private static Class<?> type(String suffix) throws ClassNotFoundException {
        return Class.forName("dev.devce.rocketnautics." + suffix, false, CruiseBridge.class.getClassLoader());
    }

    private record Api(Method instancePosition, Method manager, Method universe, Method sync,
                       Method timescale, Method ticks, Method time, Method frame, Method frameName,
                       Method orbit, Method orbitPv, Method pvPosition, Method velocity,
                       Method planets, Method planet, Method frameId, Method planetPosition, Method planetPv,
                       Method dimension, Method height, Method extras, Method star, Method radius,
                       Method planetTree, Method treeName, Method transfer, Method landable,
                       Method rotation, Method inverse, Method sphere, Method transform, Method transformVector,
                       Method duration, Method init, Constructor<?> vector, Constructor<?> coordinates,
                       Method x, Method y, Method z, Method dimensionKey, Method frameByName) {}
}
