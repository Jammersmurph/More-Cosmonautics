package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.movement.CruiseAccess;
import io.github.jammersmurph.morecosmonautics.movement.CruiseState;
import io.github.jammersmurph.morecosmonautics.navigation.CruiseCourse;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipCruiseBridgeTest {
    @Test
    void independentShipsHaveIndependentTargetsAndSharedInstancesRequireAgreement() throws Exception {
        withApi(() -> {
            var a = new Instance();
            var shipA = new Ship("test:a");
            a.loaded.add(shipA);
            var b = new Instance();
            b.loaded.add(new Ship("test:b"));
            ShipCruiseBridge.refresh(a, null);
            ShipCruiseBridge.refresh(b, null);
            assertEquals("test:a", a.state.courseTarget);
            assertEquals("test:b", b.state.courseTarget);
            assertFalse(a.state.courseConflict);
            a.loaded.add(new Ship("test:b"));
            ShipCruiseBridge.refresh(a, null);
            assertTrue(a.state.courseConflict);
            assertEquals("", a.state.courseTarget); // Never choose the first player's/ship's target.
            a.loaded.get(1).data.putString(CruiseCourse.KEY, "test:a");
            ShipCruiseBridge.refresh(a, null);
            assertFalse(a.state.courseConflict);
            assertEquals("test:a", a.state.courseTarget);
            a.loaded.get(1).data.remove(CruiseCourse.KEY);
            ShipCruiseBridge.refresh(a, null);
            assertTrue(a.state.courseConflict); // An uncharted ship did not consent to route A.
        });
    }

    @Test
    void unloadingAndReloadingCannotSilentlyDropAnotherCrewsCourseConflict() throws Exception {
        withApi(() -> {
            var instance = new Instance();
            var a = new Ship("test:a");
            var b = new Ship("test:b");
            instance.loaded.add(a);
            instance.loaded.add(b);
            ShipCruiseBridge.refresh(instance, null);
            instance.loaded.remove(b);
            instance.unloaded.put(b.id, null);
            ShipCruiseBridge.refresh(instance, null);
            assertTrue(instance.state.courseConflict);
            var saved = new CompoundTag();
            instance.state.save(saved);
            instance.state.reset();
            instance.state.load(saved);
            ShipCruiseBridge.refresh(instance, null);
            assertTrue(instance.state.courseConflict);
            instance.unloaded.clear(); // Native instance no longer owns that ship.
            ShipCruiseBridge.refresh(instance, null);
            assertFalse(instance.state.courseConflict);
            assertEquals("test:a", instance.state.courseTarget);
            instance.unloaded.put(UUID.randomUUID(), null);
            ShipCruiseBridge.refresh(instance, null);
            assertTrue(instance.state.courseConflict); // Unknown unloaded occupants must fail closed.
        });
    }

    @FunctionalInterface private interface Check { void run() throws Exception; }

    @Test
    void pendingArrivalClearsOnlyTheMatchingShipsCourseWithoutRestoringAnOldTarget() throws Exception {
        withApi(() -> {
            var instance = new Instance();
            var arrived = new Ship("test:moon");
            arrived.data.putString("unrelated", "preserved");
            var newCourse = new Ship("test:mars");
            instance.loaded.add(arrived);
            instance.loaded.add(newCourse);
            instance.state.completedCourses.put(arrived.id.toString(), "test:moon");
            instance.state.completedCourses.put(newCourse.id.toString(), "test:moon");
            ShipCruiseBridge.refresh(instance, null);
            assertFalse(arrived.data.contains(CruiseCourse.KEY));
            assertEquals("preserved", arrived.data.getString("unrelated"));
            assertEquals("test:mars", newCourse.data.getString(CruiseCourse.KEY));
            assertTrue(instance.state.completedCourses.isEmpty());
            assertTrue(instance.state.syncWanted);
        });
    }

    @Test
    void ragdollPartsArePassengersNotUnchartedShipsIncludingWhileUnloaded() throws Exception {
        var field = RagdollCompat.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        var ctor = field.getType().getDeclaredConstructors()[0];
        ctor.setAccessible(true);
        var lookup = MethodHandles.lookup();
        field.set(null, ctor.newInstance(
                lookup.findStatic(ShipCruiseBridgeTest.class, "ragdollBlocks", MethodType.methodType(java.util.List.class, Ship.class)),
                Part.class.getMethod("identity"), Part.class.getMethod("limb"),
                Ship.class.getMethod("level"), Ship.class.getMethod("id")));
        try {
            withApi(() -> {
                var instance = new Instance();
                var ship = new Ship("test:moon");
                var limb = new Ship("");
                limb.ragdoll = true;
                instance.loaded.add(ship);
                instance.loaded.add(limb);
                ShipCruiseBridge.refresh(instance, null);
                assertEquals(1, instance.state.loadedShips);
                assertEquals("test:moon", instance.state.courseTarget);
                assertFalse(instance.state.courseConflict);
                assertTrue(instance.state.ragdollBodies.contains(limb.id.toString()));
                var foreignIdentity = new Ship("");
                foreignIdentity.ragdoll = true;
                foreignIdentity.foreignLimb = UUID.randomUUID();
                instance.loaded.add(foreignIdentity);
                ShipCruiseBridge.refresh(instance, null);
                assertTrue(instance.state.courseConflict); // A carried block's foreign identity cannot hide a real ship.
                assertEquals(2, instance.state.loadedShips);
                instance.loaded.remove(foreignIdentity);
                instance.loaded.remove(limb);
                instance.unloaded.put(limb.id, null);
                var saved = new CompoundTag();
                instance.state.save(saved);
                instance.state.reset();
                instance.state.load(saved);
                ShipCruiseBridge.refresh(instance, null);
                assertFalse(instance.state.courseConflict);
                assertEquals("test:moon", instance.state.courseTarget);
                instance.loaded.clear();
                ShipCruiseBridge.refresh(instance, null);
                assertEquals(0, instance.state.loadedShips); // Rag-only instance cannot acquire ship caps.
                assertEquals("", instance.state.courseTarget);
                instance.unloaded.clear();
                ShipCruiseBridge.refresh(instance, null);
                assertTrue(instance.state.ragdollBodies.isEmpty());
            });
        } finally { field.set(null, previous); }
    }

    public static java.util.List<Part> ragdollBlocks(Ship ship) {
        return ship.ragdoll ? java.util.List.of(new Part(ship.foreignLimb == null ? ship.id : ship.foreignLimb)) : java.util.List.of();
    }
    public record Part(UUID limb) { public Part identity() { return this; } }

    private static void withApi(Check check) throws Exception {
        var field = ShipCruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        var methods = Map.of(
                "instancePosition", Instance.class.getMethod("position"),
                "collect", Instance.class.getMethod("collect", MinecraftServer.class, Consumer.class),
                "unloaded", Instance.class.getMethod("unloaded"),
                "removed", Ship.class.getMethod("removed"),
                "userData", Ship.class.getMethod("data"),
                "setUserData", Ship.class.getMethod("data", CompoundTag.class),
                "id", Ship.class.getMethod("id"));
        Object[] args = Arrays.stream(field.getType().getRecordComponents()).map(component ->
                component.getName().equals("shipType") ? Ship.class : methods.get(component.getName())).toArray();
        var ctor = field.getType().getDeclaredConstructors()[0];
        ctor.setAccessible(true);
        field.set(null, ctor.newInstance(args));
        try { check.run(); } finally { field.set(null, previous); }
    }

    public static class Instance implements CruiseAccess {
        final CruiseState state = new CruiseState();
        final ArrayList<Ship> loaded = new ArrayList<>();
        final Map<UUID, Object> unloaded = new HashMap<>();
        public CruiseState morecosmonautics$cruise() { return state; }
        public Instance position() { return this; }
        public void collect(MinecraftServer server, Consumer<Object> consumer) { loaded.forEach(consumer); }
        public Map<UUID, Object> unloaded() { return unloaded; }
    }

    public static class Ship {
        final UUID id = UUID.randomUUID();
        CompoundTag data = new CompoundTag();
        boolean ragdoll;
        UUID foreignLimb;
        Ship(String target) { data.putString(CruiseCourse.KEY, target); }
        public boolean removed() { return false; }
        public CompoundTag data() { return data; }
        public void data(CompoundTag changed) { data = changed; }
        public UUID id() { return id; }
        public Object level() { return null; }
    }
}
