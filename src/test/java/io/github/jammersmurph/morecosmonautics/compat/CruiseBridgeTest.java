package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.movement.CruiseAccess;
import io.github.jammersmurph.morecosmonautics.movement.CruiseState;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** A read-only native fixture: no orbit, velocity, force or clock setters exist. */
class CruiseBridgeTest {
    @Test
    void navigationSamplesNativeMotionAndHonorsEveryManualClockWithoutWritingIt() throws Exception {
        withApi(() -> {
            var position = new Position();
            V location = position.location, speed = position.speed;
            for (int clock : new int[]{1, 20, 0, -3, Integer.MIN_VALUE}) {
                position.clock = clock;
                CruiseBridge.prepare(position);
                var readout = CruiseBridge.readout(position, 0.0).orElseThrow();
                assertEquals(100, readout.physicalSpeed());
                assertEquals(100 * Math.abs((double) clock), readout.navigationSpeed());
                assertEquals(clock, readout.timescale());
                assertSame(location, position.location);
                assertSame(speed, position.speed);
                assertEquals(clock, position.clock);
                assertEquals(new V(100, 0, 0), CruiseBridge.cruiseVelocity(position, 0.0, position.frame()));
            }
            assertEquals("test:target", CruiseBridge.shipCourse(position));
            position.state.courseConflict = true;
            assertEquals("", CruiseBridge.shipCourse(position));
        });
    }

    @Test
    void arrivalChecksExistingSphereAndCubeEnvelopeWithoutMovingOrClearingAnything() throws Exception {
        withApi(() -> {
            var position = new Position();
            for (boolean sphere : new boolean[]{true, false}) {
                Universe.spherical = sphere;
                position.location = new V(13_001, 0, 0);
                assertFalse(CruiseBridge.hasArrived(position, "test:target"));
                position.location = new V(13_000, 0, 0); // radius + native transition + retained gravity buffer
                assertTrue(CruiseBridge.hasArrived(position, "test:target"));
                assertFalse(CruiseBridge.hasArrived(position, "test:missing"));
                assertEquals("test:target", position.state.courseTarget);
                assertEquals(new V(13_000, 0, 0), position.location);
            }
        });
    }

    @Test
    void assistanceReportsTheActualSafetyBlockerWithoutChangingMotionOrClock() throws Exception {
        withApi(() -> {
            var position = new Position();
            assertEquals("", CruiseBridge.motionAssistanceBlocker(position));
            assertTrue(CruiseBridge.outsideProtectedRegionsAtNativeClock(position));
            position.clock = 100;
            assertTrue(CruiseBridge.motionAssistanceBlocker(position).contains("100x"));
            assertEquals(100, position.clock);
            position.clock = 1;
            position.state.courseConflict = true;
            assertTrue(CruiseBridge.motionAssistanceBlocker(position).contains("conflicting or unknown"));
            position.state.courseConflict = false;
            position.location = new V(13_000, 0, 0);
            assertTrue(CruiseBridge.motionAssistanceBlocker(position).contains("envelope of target"));
            assertFalse(CruiseBridge.outsideProtectedRegionsAtNativeClock(position));
            assertEquals(new V(13_000, 0, 0), position.location);
            position.state.failed = true;
            assertTrue(CruiseBridge.motionAssistanceBlocker(position).contains("bridge failed"));
            position.state.failed = false;
            position.state.universe = null;
            assertTrue(CruiseBridge.motionAssistanceBlocker(position).contains("universe data unavailable"));
        });
    }

    static void withApi(Check check) throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        Map<String, Method> methods = Map.ofEntries(
                Map.entry("instancePosition", Position.class.getMethod("self")),
                Map.entry("manager", Position.class.getMethod("manager")),
                Map.entry("universe", Universe.class.getMethod("self")),
                Map.entry("sync", Position.class.getMethod("sync")),
                Map.entry("timescale", Position.class.getMethod("timescale")),
                Map.entry("time", Position.class.getMethod("date")),
                Map.entry("frame", Position.class.getMethod("frame")),
                Map.entry("frameName", Frame.class.getMethod("name")),
                Map.entry("transform", Frame.class.getMethod("transform", Frame.class, Double.class)),
                Map.entry("transformVector", Transform.class.getMethod("vector", V.class)),
                Map.entry("orbit", Position.class.getMethod("orbit")),
                Map.entry("orbitPv", PV.class.getMethod("pv", Double.class, Frame.class)),
                Map.entry("pvPosition", PV.class.getMethod("location")),
                Map.entry("velocity", PV.class.getMethod("speed")),
                Map.entry("frameId", Universe.class.getMethod("id", String.class)),
                Map.entry("planet", Universe.class.getMethod("planet", int.class)),
                Map.entry("planetPv", Body.class.getMethod("pv", Double.class, Frame.class)),
                Map.entry("planets", Universe.class.getMethod("bodies")),
                Map.entry("radius", Body.class.getMethod("radius")),
                Map.entry("dimension", Body.class.getMethod("self")),
                Map.entry("dimensionKey", Body.class.getMethod("key")),
                Map.entry("height", Body.class.getMethod("height")),
                Map.entry("planetPosition", Body.class.getMethod("location", Double.class, Frame.class)),
                Map.entry("extras", Body.class.getMethod("self")),
                Map.entry("star", Body.class.getMethod("star")),
                Map.entry("transfer", Body.class.getMethod("self")),
                Map.entry("landable", Body.class.getMethod("landable")),
                Map.entry("planetTree", Body.class.getMethod("self")),
                Map.entry("treeName", Body.class.getMethod("name")),
                Map.entry("rotation", Body.class.getMethod("rotation", Double.class)),
                Map.entry("inverse", Body.class.getMethod("inverse", V.class)),
                Map.entry("sphere", Universe.class.getMethod("sphere")),
                Map.entry("x", V.class.getMethod("x")),
                Map.entry("y", V.class.getMethod("y")),
                Map.entry("z", V.class.getMethod("z")));
        var ctor = field.getType().getDeclaredConstructors()[0];
        ctor.setAccessible(true);
        Object[] args = Arrays.stream(field.getType().getRecordComponents()).map(component -> {
            try {
                return component.getName().equals("vector")
                        ? V.class.getConstructor(double.class, double.class, double.class)
                        : Objects.requireNonNull(methods.get(component.getName()), component.getName());
            } catch (Exception e) { throw new AssertionError(e); }
        }).toArray();
        field.set(null, ctor.newInstance(args));
        try { check.run(); } finally { field.set(null, previous); }
    }

    interface Check { void run() throws Exception; }
    public record V(double x, double y, double z) {}
    public record Frame(String name) {
        public Transform transform(Frame other, Double date) { return new Transform(); }
    }
    public static class Transform { public V vector(V vector) { return vector; } }
    public record PV(V location, V speed) {
        public PV pv(Double date, Frame frame) { return this; }
    }
    public static class Position implements CruiseAccess {
        final CruiseState state = new CruiseState();
        final Universe universe = new Universe();
        V location = new V(-1_000_000, 0, 0);
        final V speed = new V(125, 10, -5);
        int clock = 1;
        public Position() {
            state.universe = universe;
            state.anchor = "departure";
            state.courseTarget = "test:target";
        }
        public CruiseState morecosmonautics$cruise() { return state; }
        public Position self() { return this; }
        public Universe manager() { return universe; }
        public void sync() {}
        public int timescale() { return clock; }
        public Double date() { return 0.0; }
        public Frame frame() { return new Frame("root"); }
        public PV orbit() { return new PV(location, speed); }
    }
    public static class Universe {
        static boolean spherical = true;
        final Body departure = new Body("departure", new V(-100_000_000, 0, 0));
        final Body target = new Body("target", new V(0, 0, 0));
        public Universe self() { return this; }
        public OptionalInt id(String name) {
            return name.equals("departure") ? OptionalInt.of(0)
                    : name.equals("target") ? OptionalInt.of(1) : OptionalInt.empty();
        }
        public Body planet(int id) { return id == 0 ? departure : target; }
        public List<Body> bodies() { return List.of(departure, target); }
        public static boolean sphere() { return spherical; }
    }
    public record Body(String name, V position) {
        public PV pv(Double date, Frame frame) { return new PV(position, new V(25, 10, -5)); }
        public double radius() { return 1000; }
        public int height() { return 2000; }
        public Body self() { return this; }
        public ResourceKey<Level> key() {
            return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("test:" + name));
        }
        public V location(Double date, Frame frame) { return position; }
        public boolean star() { return false; }
        public boolean landable() { return true; }
        public Body rotation(Double date) { return this; }
        public V inverse(V vector) { return vector; }
    }
}
