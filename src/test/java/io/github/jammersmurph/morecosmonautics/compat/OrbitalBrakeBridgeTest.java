package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.brake.BrakeRules;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridgeTest.Frame;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridgeTest.PV;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridgeTest.Universe;
import io.github.jammersmurph.morecosmonautics.compat.CruiseBridgeTest.V;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Executable optional-API fixtures; no local Sable/Cosmonautics JAR is required. */
class OrbitalBrakeBridgeTest {
    @Test
    void fullBlockBrakeStopsAllFrameVelocityWithoutChangingPositionClockOrSpin() throws Exception {
        withApi(() -> {
            var position = new Position();
            position.location = new V(13_000, 0, 0); // Protected envelope; explicit block assistance is allowed.
            position.clock = -20;
            position.state.courseConflict = true; // Course metadata is not a brake-block veto.
            var instance = new Instance();
            var ship = new Ship();
            var spin = new Vector3d(ship.handle.spin);
            OrbitalBrakeBridge.brakeOrbit(instance, position, 15);
            OrbitalBrakeBridge.brakeLocalBlock(ship, 15);
            assertEquals(new V(0, 0, 0), position.motion);
            assertEquals(new V(13_000, 0, 0), position.location);
            assertEquals(-20, position.clock);
            assertEquals("test:target", position.state.courseTarget);
            assertEquals(new Vector3d(), ship.handle.linear);
            assertEquals(spin, ship.handle.spin);
            assertEquals(1, instance.syncs);
            assertEquals(1, instance.manager.dirty);
        });
    }

    @Test
    void analogBrakeDampsEveryVelocityAxisWithoutAnyNavigationReference() throws Exception {
        withApi(() -> {
            var position = new Position();
            var ship = new Ship();
            var before = new Vector3d(ship.handle.linear);
            double kept = BrakeRules.retention(7, BrakeRules.TICK_SECONDS);
            position.state.universe = null;
            position.state.failed = true;
            OrbitalBrakeBridge.brakeOrbit(new Instance(), position, 7);
            OrbitalBrakeBridge.brakeLocalBlock(ship, 7);
            assertEquals(125 * kept, position.motion.x(), 1e-10);
            assertEquals(10 * kept, position.motion.y(), 1e-10);
            assertEquals(-5 * kept, position.motion.z(), 1e-10);
            assertTrue(new Vector3d(before).mul(kept).distance(ship.handle.linear) < 1e-10);
        });
    }

    @Test
    void orbitalFailureRollsBackLocalMotionAndDoesNotDirtyOrSync() throws Exception {
        withApi(() -> {
            var position = new Position();
            position.rejectOnce = true;
            var instance = new Instance();
            var ship = new Ship();
            var before = new Vector3d(ship.handle.linear);
            assertThrows(ReflectiveOperationException.class,
                    () -> OrbitalBrakeBridge.brakeOrbit(instance, position, 15));
            assertEquals(new V(125, 10, -5), position.motion);
            assertEquals(before, ship.handle.linear);
            assertEquals(0, instance.syncs);
            assertEquals(0, instance.manager.dirty);
        });
    }

    @Test
    void localOnlyBrakingCannotChangeAnOrbitOrAnotherShip() throws Exception {
        withApi(() -> {
            var own = new Ship();
            var other = new Ship();
            var otherMotion = new Vector3d(other.handle.linear);
            OrbitalBrakeBridge.brakeLocalBlock(own, 0);
            assertEquals(0, own.handle.writes);
            OrbitalBrakeBridge.brakeLocalBlock(own, 15);
            assertEquals(new Vector3d(), own.handle.linear);
            assertEquals(otherMotion, other.handle.linear);
            assertEquals(0, other.handle.writes);
            assertEquals(new Vector3d(1, -2, 3), own.handle.spin);
        });
    }

    private static void withApi(CruiseBridgeTest.Check check) throws Exception {
        CruiseBridgeTest.withApi(() -> {
            var field = OrbitalBrakeBridge.class.getDeclaredField("api");
            field.setAccessible(true);
            Object previous = field.get(null);
            Map<String, Object> values = new HashMap<>();
            values.put("shipType", Ship.class);
            values.put("id", Ship.class.getMethod("id"));
            values.put("removed", Ship.class.getMethod("removed"));
            values.put("time", Position.class.getMethod("date"));
            values.put("frame", Position.class.getMethod("frame"));
            values.put("currentPv", Position.class.getMethod("coordinates"));
            values.put("pvPosition", Coordinates.class.getMethod("position"));
            values.put("pvVelocity", Coordinates.class.getMethod("velocity"));
            values.put("coordinates", Coordinates.class.getConstructor(Double.class, V.class, V.class));
            values.put("vector", V.class.getConstructor(double.class, double.class, double.class));
            for (String axis : new String[]{"x", "y", "z"}) values.put(axis, V.class.getMethod(axis));
            values.put("init", Position.class.getMethod("init", Universe.class, Frame.class, Coordinates.class));
            values.put("handle", Handle.class.getMethod("of", Ship.class));
            values.put("valid", Handle.class.getMethod("valid"));
            values.put("localVelocity", Handle.class.getMethod("linear", Vector3d.class));
            values.put("addVelocity", Handle.class.getMethod("add", Vector3dc.class, Vector3dc.class));
            values.put("sync", Instance.class.getMethod("sync"));
            values.put("manager", Instance.class.getMethod("manager"));
            values.put("dirty", Manager.class.getMethod("dirty"));
            values.put("universe", Manager.class.getMethod("universe"));
            var components = field.getType().getRecordComponents();
            Object[] args = new Object[components.length];
            for (int i = 0; i < args.length; i++) args[i] = values.get(components[i].getName());
            var constructor = field.getType().getDeclaredConstructors()[0];
            constructor.setAccessible(true);
            field.set(null, constructor.newInstance(args));
            try { check.run(); } finally { field.set(null, previous); }
        });
    }

    public record Coordinates(Double date, V position, V velocity) {}
    public static class Position extends CruiseBridgeTest.Position {
        V motion = new V(125, 10, -5);
        boolean rejectOnce;
        @Override public PV orbit() { return new PV(location, motion); }
        public Coordinates coordinates() { return new Coordinates(date(), location, motion); }
        public void init(Universe universe, Frame frame, Coordinates coords) {
            if (rejectOnce) { rejectOnce = false; throw new IllegalStateException("Rejected native orbit"); }
            location = coords.position();
            motion = coords.velocity();
        }
    }
    public static class Ship {
        final UUID id = UUID.randomUUID();
        final Handle handle = new Handle();
        public UUID id() { return id; }
        public boolean removed() { return false; }
    }
    public static class Handle {
        final Vector3d linear = new Vector3d(12, -3, 4);
        final Vector3d spin = new Vector3d(1, -2, 3);
        int writes;
        public static Handle of(Ship ship) { return ship.handle; }
        public boolean valid() { return true; }
        public Vector3d linear(Vector3d result) { return result.set(linear); }
        public void add(Vector3dc linear, Vector3dc angular) {
            writes++;
            this.linear.add(linear);
            spin.add(angular);
        }
    }
    public static class Instance {
        final Manager manager = new Manager();
        int syncs;
        public Manager manager() { return manager; }
        public void sync() { syncs++; }
    }
    public static class Manager {
        int dirty;
        public void dirty() { dirty++; }
        public Universe universe() { return new Universe(); }
    }
}
