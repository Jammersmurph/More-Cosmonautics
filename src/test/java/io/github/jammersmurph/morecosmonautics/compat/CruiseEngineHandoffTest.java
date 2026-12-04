package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector;
import java.lang.reflect.Method;
import java.util.UUID;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CruiseEngineHandoffTest {
    @Test
    void acceptedQueuedEngineTranslationTransfersOnceButRcsRemainderAndFullTorqueStayNative() throws Exception {
        withApi(() -> {
            var body = new Handle();
            var orbit = new Orbit();
            var capture = capture(body, orbit);
            // Engine (10,0,0), other queued forces (0,2,0). World axes are rotated.
            applyCaptured(capture, new Vector3d(10, 2, 0), new Vector3d(0, 0, 9),
                    new Vector3d(10, 0, 0), body);
            assertEquals(new Vector3d(0, 10, 0), orbit.velocity);
            assertEquals(new Vector3d(-2, 0, 0), body.velocity);
            assertEquals(new Vector3d(0, 0, 9), body.angular);
            assertEquals(1, orbit.deliveries);
            assertEquals(2, body.submissions);
            assertEquals(new Vector3d(-2, 10, 0), body.velocity.add(orbit.velocity, new Vector3d()));
        });
    }

    @Test
    void directAtPointBrakingKeepsTorqueAndDoesNotErasePreexistingLocalDrift() throws Exception {
        withApi(() -> {
            var body = new Handle();
            body.velocity.set(3, 4, 5);
            var orbit = new Orbit();
            var capture = capture(body, orbit);
            body.submit(new Vector3d(-10, 0, 0), new Vector3d(1, 2, 3), true);
            CruiseEngineHandoff.finish(capture);
            assertEquals(new Vector3d(3, 4, 5), body.velocity);
            assertEquals(new Vector3d(0, -10, 0), orbit.velocity);
            assertEquals(new Vector3d(1, 2, 3), body.angular);
            assertEquals(1, orbit.deliveries);
        });
    }

    @Test
    void rejectedNativeImpulseDoesNotBypassFreezeAndIneligibleCaptureKeepsWholeNativeTotal() throws Exception {
        withApi(() -> {
            var frozen = new Handle();
            frozen.frozen = true;
            var orbit = new Orbit();
            applyCaptured(capture(frozen, orbit), new Vector3d(10, 2, 0), new Vector3d(1, 2, 3),
                    new Vector3d(10, 0, 0), frozen);
            assertEquals(0, orbit.deliveries);
            assertEquals(new Vector3d(), frozen.velocity);
            assertEquals(new Vector3d(), frozen.angular);
            var nativeBody = new Handle();
            applyCaptured(null, new Vector3d(10, 2, 0), new Vector3d(1, 2, 3),
                    new Vector3d(10, 0, 0), nativeBody);
            assertEquals(1, nativeBody.submissions);
            assertEquals(new Vector3d(-2, 10, 0), nativeBody.velocity);
            assertEquals(new Vector3d(1, 2, 3), nativeBody.angular);
        });
    }

    private static CruiseEngineHandoff.Capture capture(Handle body, Orbit orbit) {
        return new CruiseEngineHandoff.Capture(body,
                new ShipCruiseBridge.Context(null, orbit, null, new UUID(0, 1), 1),
                new Vector(body.velocity.x, body.velocity.y, body.velocity.z));
    }

    private static void applyCaptured(CruiseEngineHandoff.Capture capture, Vector3dc force, Vector3dc torque,
            Vector3dc engine, Handle handle) throws Exception {
        Method method = CruiseEngineHandoff.class.getDeclaredMethod("applyCaptured", CruiseEngineHandoff.Capture.class,
                Vector3dc.class, Vector3dc.class, boolean.class, Vector3dc.class, CruiseEngineHandoff.Submit.class);
        method.setAccessible(true);
        method.invoke(null, capture, force, torque, true, engine, (CruiseEngineHandoff.Submit) handle::submit);
    }

    @FunctionalInterface private interface Check { void run() throws Exception; }
    private static void withApi(Check check) throws Exception {
        var field = CruiseEngineHandoff.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        var constructor = field.getType().getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        field.set(null, constructor.newInstance(Handle.class.getMethod("valid"),
                Handle.class.getMethod("velocity", Vector3d.class),
                Handle.class.getMethod("add", Vector3dc.class, Vector3dc.class),
                Orbit.class.getMethod("export", UUID.class, Vector3dc.class, double.class), null));
        try { check.run(); } finally { field.set(null, previous); }
    }

    public static class Handle {
        final Vector3d velocity = new Vector3d(), angular = new Vector3d();
        boolean frozen;
        int submissions;
        public boolean valid() { return true; }
        public Vector3d velocity(Vector3d dest) { return dest.set(velocity); }
        public void add(Vector3dc linear, Vector3dc torque) { velocity.add(linear); angular.add(torque); }
        void submit(Vector3dc linear, Vector3dc torque, boolean wake) {
            submissions++;
            if (frozen) return;
            velocity.add(-linear.y(), linear.x(), linear.z()); // Simulated native local-to-world response.
            angular.add(torque);
        }
    }

    public static class Orbit {
        final Vector3d velocity = new Vector3d();
        int deliveries;
        public void export(UUID id, Vector3dc delta, double mass) { velocity.add(delta); deliveries++; }
    }
}
