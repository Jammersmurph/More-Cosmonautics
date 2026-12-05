package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.movement.CruiseAccess;
import io.github.jammersmurph.morecosmonautics.movement.CruiseState;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Optional;
import io.github.jammersmurph.morecosmonautics.movement.CruiseMetric;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises the actual bridge's envelope/frame decision without local upstream JARs. */
class CruiseBridgeTest {
    @Test
    void reportedFortyFourDegreeDriftGetsNoBoostAndCanBeManuallyCorrectedAtOneHundredMetersPerSecond() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var p = new Position();
            p.state.serverOwned = true;
            p.state.loadedShips = 1;
            p.state.factor = 500;
            p.state.offCourseSpeedLimit = 100;
            V background = new V(-35686, 0, 26002);
            p.universe.departure.velocity = background;
            double angle = Math.toRadians(44.3288589764);
            p.speed = new V(background.x + 15309 * Math.cos(angle),
                    15309 * Math.sin(angle), background.z);
            assertEquals(1, CruiseBridge.readout(p, 0.0).orElseThrow().activeFactor());
            V here = p.location;
            CruiseBridge.before(p, p.universe);
            assertEquals(background.x + 100 * Math.cos(angle), p.speed.x, 1e-8);
            assertEquals(100 * Math.sin(angle), p.speed.y, 1e-8);
            assertEquals(background.z, p.speed.z);
            assertEquals(here, p.location);
            assertEquals(0, p.ticks);
            assertEquals(1, CruiseBridge.readout(p, 0.0).orElseThrow().activeFactor());
            assertTrue(CruiseBridge.allowsImmediateShipHandoff(p)); // Corrective engine input remains available.
            p.speed = new V(background.x + 500, 0, background.z); // Explicit engine-driven realignment.
            V aligned = p.speed;
            CruiseBridge.before(p, p.universe);
            assertEquals(aligned, p.speed);
            assertEquals(500, CruiseBridge.readout(p, 0.0).orElseThrow().activeFactor(), 1e-8);
            assertFalse(p.state.failed);
        } finally { field.set(null, previous); }
    }

    @Test
    void precisionConeStopsRewardingOffCourseTravelEvenWithPhysicalBrakingDisabled() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var p = new Position();
            p.state.factor = 500;
            p.state.offCourseSpeedLimit = 0;
            double previousFactor = 501;
            for (double degrees : new double[]{0, 10, 12.5, 14.99, 15, 30, 44, 90, 180}) {
                double angle = Math.toRadians(degrees);
                p.speed = new V(100 * Math.cos(angle), 100 * Math.sin(angle), 0);
                V speed = p.speed;
                var readout = CruiseBridge.readout(p, 0.0).orElseThrow();
                double expected = 1 + 499 * Math.pow(Math.max(0, Math.cos(angle)), 4)
                        * io.github.jammersmurph.morecosmonautics.movement.OffCourseBrake.boostWeight(degrees);
                assertEquals(expected, readout.activeFactor(), 1e-8, "angle=" + degrees);
                assertTrue(readout.activeFactor() <= previousFactor + 1e-8);
                previousFactor = readout.activeFactor();
                assertEquals(speed, p.speed); // Readout never brakes or steers.
            }
        } finally { field.set(null, previous); }
    }

    @Test
    void emptyGasGiantFrameCompressesButNearbyBodiesAndCrossingsReturnToNativeScale() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var position = new Position();
            var far = CruiseBridge.readout(position, 0.0).orElseThrow();
            assertEquals(1000, far.activeFactor(), 1e-9);
            assertEquals("active", far.reason());
            assertEquals(1000 * far.physicalSpeed(), far.navigationSpeed(), 1e-9);

            // Radius 1000 + native transition 2000 + gravity buffer 10000.
            position.location = new V(-12_999, 0, 0);
            var near = CruiseBridge.readout(position, 0.0).orElseThrow();
            assertEquals(1, near.activeFactor());
            assertEquals("near_body", near.reason());
            assertEquals("gas_giant", near.body());

            // Both unbounded endpoints are outside: sweep must stop BEFORE the body.
            position.location = new V(-20_000, 0, 0);
            position.speed = new V(1_000_000, 0, 0);
            var crossing = CruiseBridge.readout(position, 0.0).orElseThrow();
            assertTrue(crossing.activeFactor() > 1 && crossing.activeFactor() < 1000);
            assertEquals("approach", crossing.reason());
            double extra = (crossing.activeFactor() - 1) * crossing.physicalSpeed() * 0.05;
            assertEquals(-13_001, position.location.x() + extra, 1e-8);

            // Expanded cube corners stay native too, not just a central sphere.
            position.universe.sphere = false;
            position.location = new V(12_999, 12_999, 12_999);
            assertEquals(1, CruiseBridge.readout(position, 0.0).orElseThrow().activeFactor());
            assertFalse(position.state.failed);
        } finally {
            field.set(null, previous);
        }
    }

    @Test
    void unchartedOrClearedCourseNeverAddsTravelOrMappedVelocity() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var position = new Position();
            position.state.courseTarget = "";
            V start = position.location;
            nativeTick(position);
            assertEquals(start.x + 5, position.location.x, 1e-8); // Native 100 m/s * 0.05 s, not 5000 m.
            assertEquals("no_course", CruiseBridge.readout(position, 0.0).orElseThrow().reason());
            V nativeVelocity = new V(100, 0, 0), nativePosition = position.location;
            assertSame(nativeVelocity, CruiseBridge.navigationVelocity(position, 0.0, new Frame("root"), nativeVelocity));
            assertSame(nativePosition, CruiseBridge.extrapolate(position, 0.1, nativePosition));
            assertSame(nativePosition, CruiseBridge.navigationPosition(position, 0.1, new Frame("root"), nativePosition));
            position.state.courseTarget = "test:gas_giant";
            start = position.location;
            nativeTick(position);
            assertEquals(start.x + 5000, position.location.x, 1e-8);
            position.state.courseTarget = ""; // Clear course without resetting existing physical velocity.
            start = position.location;
            nativeTick(position);
            assertEquals(start.x + 5, position.location.x, 1e-8);
            assertEquals(new V(100, 0, 0), position.speed);
            assertFalse(position.state.failed);
        } finally {
            field.set(null, previous);
        }
    }

    public static double duration(Double reference) { return 0.1; }

    @Test
    void courseArrivalUsesTheExistingTargetEnvelopeAndDoesNotRequireCompression() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var p = new Position();
            p.state.enabled = false;
            p.location = new V(-13_000.01, 0, 0);
            assertFalse(CruiseBridge.hasArrived(p, "test:gas_giant"));
            p.location = new V(-13_000, 0, 0);
            V here = p.location, speed = p.speed;
            assertTrue(CruiseBridge.hasArrived(p, "test:gas_giant"));
            assertFalse(CruiseBridge.hasArrived(p, "test:missing"));
            assertFalse(CruiseBridge.hasArrived(p, ""));
            assertEquals(here, p.location);
            assertEquals(speed, p.speed);
            p.location = p.universe.departure.location;
            assertFalse(CruiseBridge.hasArrived(p, "test:gas_giant")); // Merely near another body is not arrival.
        } finally { field.set(null, previous); }
    }

    @Test
    void arrivalRespectsNativeSphereVersusCubeGeometry() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var p = new Position();
            p.location = new V(-12_000, 12_000, 0);
            assertFalse(CruiseBridge.hasArrived(p, "test:gas_giant"));
            p.universe.sphere = false;
            assertTrue(CruiseBridge.hasArrived(p, "test:gas_giant"));
        } finally { field.set(null, previous); }
    }

    @Test
    void heightBoundaryStopsNativeVerticalMomentumWithoutACourseOrCompression() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            for (double sign : new double[]{-1, 1}) {
                var p = new Position();
                p.state.enabled = false;
                p.state.serverOwned = true;
                p.state.loadedShips = 1;
                p.state.courseTarget = "";
                p.state.heightLimit = 10_000_000;
                p.location = new V(-1_000_000, sign * (10_000_000 - 1), 0);
                p.speed = new V(200, sign * 100, -300);
                CruiseBridge.before(p, p.universe);
                p.location = new V(-999_990, sign * (10_000_000 + 4), -15); // Native 0.05s propagation.
                p.ticks++;
                CruiseBridge.after(p);
                assertEquals(new V(-999_990, sign * 10_000_000, -15), p.location);
                assertEquals(new V(200, 0, -300), p.speed);
                assertEquals(1, p.ticks);
                assertFalse(p.state.failed);
            }
        } finally { field.set(null, previous); }
    }

    @Test
    void existingHighShipsCanReturnButNotRiseAndManualClocksAndNearBodyFlightRemainNative() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var p = new Position();
            p.state.serverOwned = true;
            p.state.loadedShips = 1;
            p.state.heightLimit = 10_000_000;
            p.location = new V(-1_000_000, 325_000_000, 0);
            V here = p.location;
            p.speed = new V(200, 100, -300);
            CruiseBridge.before(p, p.universe);
            assertEquals(here, p.location);
            assertEquals(new V(200, 0, -300), p.speed);
            p.speed = new V(200, -100, -300);
            CruiseBridge.before(p, p.universe);
            assertEquals(new V(200, -100, -300), p.speed);
            p.clock = 20;
            p.speed = new V(200, 100, -300);
            CruiseBridge.before(p, p.universe);
            assertEquals(new V(200, 100, -300), p.speed);
            p.clock = 1;
            p.universe.departure.location = here; // Inside a landable body's protected region.
            CruiseBridge.before(p, p.universe);
            assertFalse(p.state.heightSampled);
            assertEquals(new V(200, 100, -300), p.speed);
            assertFalse(p.state.failed);
        } finally { field.set(null, previous); }
    }

    @Test
    void compressedTravelAndClientPredictionCannotCrossTheHeightBoundary() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var p = new Position();
            p.state.serverOwned = true;
            p.state.loadedShips = 1;
            p.state.heightLimit = 10_000_000;
            p.location = new V(-1_000_000, 9_999_999, 0);
            p.speed = new V(100, 100, 0);
            p.universe.giant.location = new V(1e9, 1e9, 0);
            V predicted = (V) CruiseBridge.extrapolate(p, 0.1, p.location);
            assertTrue(predicted.y <= 10_000_000);
            CruiseBridge.before(p, p.universe);
            p.ticks++;
            CruiseBridge.after(p);
            assertEquals(10_000_000, p.location.y, 1e-8);
            assertTrue(p.location.x > -1_000_000);
            assertEquals(new V(100, 0, 0), p.speed);
            assertFalse(p.state.failed);
        } finally { field.set(null, previous); }
    }

    @Test
    void highCustomPlanetExpandsTheLimitWithoutChangingItsPosition() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var p = new Position();
            p.state.serverOwned = true;
            p.state.loadedShips = 1;
            p.state.heightLimit = 10_000_000;
            p.universe.departure.location = new V(-100_000_000, 50_000_000, 0);
            p.location = new V(-1_000_000, 10_000_001, 0);
            p.speed = new V(0, 100, 0);
            CruiseBridge.before(p, p.universe);
            assertEquals(new V(0, 100, 0), p.speed);
            assertEquals(50_000_000, p.universe.departure.location.y);
            assertFalse(p.state.failed);
        } finally { field.set(null, previous); }
    }

    @Test
    void nativeOnlyPredictionsRespectBothBoundariesWithoutMutatingPhysicalState() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            for (double sign : new double[]{-1, 1}) {
                var p = new Position();
                p.state.enabled = false;
                p.state.heightLimit = 10_000_000;
                p.predictNative = true;
                p.location = new V(-1_000_000, sign * 9_999_999, 0);
                p.speed = new V(100, sign * 100, 0);
                V here = p.location, speed = p.speed;
                V raw = new V(-999_990, sign * 10_000_009, 0);
                V projected = (V) CruiseBridge.extrapolate(p, 0.1, raw);
                assertEquals(new V(-999_990, sign * 10_000_000, 0), projected);
                assertEquals(projected, CruiseBridge.navigationPosition(p, 0.1, new Frame("root"), raw));
                assertEquals(here, p.location);
                assertEquals(speed, p.speed);
                assertFalse(p.state.serverOwned);
                assertFalse(p.state.failed);
            }
        } finally { field.set(null, previous); }
    }

    @Test
    void savedFlightGeometryKeepsTrueEarthDirectedCruiseUncapped() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var position = new Position();
            position.state.serverOwned = true;
            position.state.loadedShips = 1;
            position.state.offCourseSpeedLimit = 100;
            position.location = new V(-1547563768.3357227, 324876509.9286326, -3291380590.1284475);
            position.universe.giant.location = new V(-1378507326.7945416, 0, -3754959061.0249963);
            V background = new V(-39009.76124552433, 0, 14321.125961565596);
            position.universe.departure.velocity = background;
            position.speed = new V(-39002.632799262974, -99.63020620014899, 14316.329372526172);
            assertEquals(52.705871413417015,
                    CruiseBridge.readout(position, 0.0).orElseThrow().courseErrorDegrees(), 1e-7);
            CruiseBridge.before(position, position.universe);
            var bearing = new io.github.jammersmurph.morecosmonautics.movement.CruiseMetric.Vector(
                    169056441.5411811, -324876509.9286326, -463578470.89654875);
            var aligned = bearing.multiply(500 / bearing.length());
            position.speed = new V(background.x + aligned.x(), background.y + aligned.y(), background.z + aligned.z());
            V speed = position.speed, here = position.location;
            CruiseBridge.before(position, position.universe);
            assertEquals(speed, position.speed); // A real 500 m/s Earth-directed cruise is not capped.
            assertEquals(here, position.location);
            assertEquals(0, position.ticks);
            var readout = CruiseBridge.readout(position, 0.0).orElseThrow();
            assertEquals(0, readout.courseErrorDegrees(), 1e-5);
            assertEquals(1000, readout.activeFactor(), 1e-6);
            assertFalse(position.state.failed);
        } finally { field.set(null, previous); }
    }

    @Test
    void serverShipOffCourseBrakeNeedsACourseAndPreservesBackgroundPositionClockAndExemptions() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var position = new Position();
            position.state.serverOwned = true;
            position.state.loadedShips = 1;
            position.state.offCourseSpeedLimit = 100;
            position.universe.departure.velocity = new V(25_000, 0, 0);
            position.speed = new V(24_000, 0, 0); // -1000 m/s cruise, plus 25 km/s inherited motion.
            V here = position.location;
            CruiseBridge.before(position, position.universe);
            assertEquals(new V(24_900, 0, 0), position.speed);
            assertEquals(here, position.location);
            assertEquals(0, position.ticks);
            assertTrue(position.state.syncWanted);
            assertEquals("off_course_limit", CruiseBridge.readout(position, 0.0).orElseThrow().reason());
            assertEquals(1, CruiseBridge.readout(position, 0.0).orElseThrow().activeFactor());

            position.state.courseTarget = "";
            position.speed = new V(24_000, 0, 0);
            CruiseBridge.before(position, position.universe);
            assertEquals(new V(24_000, 0, 0), position.speed); // NO target = NO limit.
            assertEquals("no_course", CruiseBridge.readout(position, 0.0).orElseThrow().reason());
            position.state.courseTarget = "test:gas_giant";
            position.speed = new V(26_000, 0, 0);
            CruiseBridge.before(position, position.universe);
            assertEquals(new V(26_000, 0, 0), position.speed); // On course is not capped.

            for (String exemption : List.of("shared-conflict", "no-ship", "client", "manual-clock", "near-body", "disabled")) {
                position.state.courseConflict = exemption.equals("shared-conflict");
                position.state.loadedShips = exemption.equals("no-ship") ? 0 : 1;
                position.state.serverOwned = !exemption.equals("client");
                position.clock = exemption.equals("manual-clock") ? 20 : 1;
                position.location = exemption.equals("near-body") ? new V(-12_999, 0, 0) : here;
                position.state.offCourseSpeedLimit = exemption.equals("disabled") ? 0 : 100;
                position.speed = new V(24_000, 0, 0);
                CruiseBridge.before(position, position.universe);
                assertEquals(new V(24_000, 0, 0), position.speed, exemption);
            }
            assertFalse(position.state.failed);
        } finally { field.set(null, previous); }
    }

    @Test
    void arrowAlignmentEnablesBoostEvenIfMovingTargetHasNoEtaAndApproachFadesToNative() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var position = new Position();
            position.universe.giant.velocity = new V(200_000, 0, 0); // ETA would report receding.
            assertEquals(1000, CruiseBridge.readout(position, 0.0).orElseThrow().activeFactor());
            assertEquals(new V(100_000, 0, 0), CruiseBridge.cruiseVelocity(position, 0.0, new Frame("root")));
            assertEquals(0, CruiseBridge.readout(position, 0.0).orElseThrow().courseErrorDegrees(), 1e-6);
            position.universe.giant.velocity = new V(0, 0, 0);
            for (double gap : new double[]{100_000, 50_000, 10_000, 1000, 0, -1}) {
                position.location = new V(-13_000 - gap, 0, 0);
                var readout = CruiseBridge.readout(position, 0.0).orElseThrow();
                double expected = 1 + 999 * CruiseMetric.approachWeight(gap);
                assertEquals(expected, readout.activeFactor(), 1e-8);
                assertEquals(new V(100, 0, 0), position.speed);
            }
            position.location = new V(-1_000_000, 0, 0);
            position.speed = new V(-100, 0, 0);
            assertEquals(1, CruiseBridge.readout(position, 0.0).orElseThrow().activeFactor());
            assertEquals(new V(-100, 0, 0), CruiseBridge.cruiseVelocity(position, 0.0, new Frame("root")));
            assertFalse(position.state.failed);
        } finally {
            field.set(null, previous);
        }
    }

    @Test
    void targetGateIsPerConsensusWhileNearBodyProtectionAndCorrectiveEngineHandoffRemainIndependent() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var position = new Position();
            position.state.courseTarget = "test:gas_giant";
            assertEquals(1000, CruiseBridge.readout(position, 0.0).orElseThrow().activeFactor());
            position.speed = new V(-100, 0, 0);
            assertEquals("off_course", CruiseBridge.readout(position, 0.0).orElseThrow().reason());
            assertEquals(1, CruiseBridge.readout(position, 0.0).orElseThrow().activeFactor());
            assertTrue(CruiseBridge.allowsImmediateShipHandoff(position)); // Reverse/lateral correction still works.
            position.state.courseTarget = "";
            assertEquals(1, CruiseBridge.readout(position, 0.0).orElseThrow().activeFactor());
            assertEquals("no_course", CruiseBridge.readout(position, 0.0).orElseThrow().reason());
            position.state.courseConflict = true;
            assertEquals("course_conflict", CruiseBridge.readout(position, 0.0).orElseThrow().reason());
            assertFalse(CruiseBridge.allowsImmediateShipHandoff(position));
            position.state.courseConflict = false;
            position.state.courseTarget = "test:missing";
            assertEquals("target_unavailable", CruiseBridge.readout(position, 0.0).orElseThrow().reason());
            position.state.courseTarget = "";
            position.speed = new V(0, 0, 0);
            assertTrue(CruiseBridge.allowsImmediateShipHandoff(position)); // Must work from rest.
            position.location = new V(-12_999, 0, 0);
            assertFalse(CruiseBridge.allowsImmediateShipHandoff(position));
            position.universe.sphere = false;
            position.location = new V(12_999, 12_999, 12_999);
            assertFalse(CruiseBridge.allowsImmediateShipHandoff(position));
        } finally {
            field.set(null, previous);
        }
    }

    @Test
    void compressionRebasesPositionWithoutRestoringOldVelocityOrLockingDirection() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            for (int factor : new int[]{1, 1000}) {
                var position = new Position();
                position.state.factor = factor;
                position.state.enabled = factor > 1;
                V original = position.location;
                for (V velocity : List.of(new V(100, 0, 0), new V(50, 0, 0),
                        new V(0, 0, 0), new V(-100, 0, 0), new V(0, 100, 0), new V(0, 0, -100))) {
                    position.speed = velocity; // A delivered native impulse changes physical velocity.
                    // Each directed leg has its own explicit target ahead of the new velocity.
                    position.universe.giant.location = new V(position.location.x + velocity.x * 1e6,
                            position.location.y + velocity.y * 1e6, position.location.z + velocity.z * 1e6);
                    V start = position.location;
                    nativeTick(position);
                    assertEquals(velocity, position.speed, "Rebase must never resurrect the previous velocity");
                    assertEquals(start.x + velocity.x * 0.05 * factor, position.location.x, 1e-6);
                    assertEquals(start.y + velocity.y * 0.05 * factor, position.location.y, 1e-6);
                    assertEquals(start.z + velocity.z * 0.05 * factor, position.location.z, 1e-6);
                    assertFalse(position.state.failed);
                }
                assertNotEquals(original, position.location);
                assertEquals(6, position.ticks); // Mapping never changes the clock.
            }
        } finally {
            field.set(null, previous);
        }
    }

    @Test
    void nativeImpulseTraceSeesSignedBrakingAndSidewaysChangesButNotCompressedDisplacement() throws Exception {
        var field = CruiseBridge.class.getDeclaredField("api");
        field.setAccessible(true);
        Object previous = field.get(null);
        try {
            field.set(null, fixtureApi(field.getType()));
            var position = new Position();
            CruiseBridge.captureImpulseBaseline(position);
            position.speed = new V(75, 10, -5);
            CruiseBridge.prepare(position, 1000, 0);
            assertEquals(new CruiseMetric.Vector(-25, 10, -5), position.state.lastOrbitalImpulse);
            assertFalse(position.state.impulseTraceFailed);
            long deliveryTick = position.state.lastOrbitalImpulseTicks;
            nativeTick(position);
            V before = position.location;
            CruiseBridge.captureImpulseBaseline(position);
            CruiseBridge.prepare(position, 1000, 0);
            assertEquals(before, position.location); // Diagnosis is read-only.
            assertEquals(deliveryTick, position.state.lastOrbitalImpulseTicks);
            assertEquals(new CruiseMetric.Vector(-25, 10, -5), position.state.lastOrbitalImpulse);
        } finally {
            field.set(null, previous);
        }
    }

    private static void nativeTick(Position position) {
        CruiseBridge.before(position, position.universe);
        V p = position.location, v = position.speed;
        position.location = new V(p.x + v.x * 0.05, p.y + v.y * 0.05, p.z + v.z * 0.05);
        position.ticks++;
        CruiseBridge.after(position);
    }

    private static Object fixtureApi(Class<?> apiType) throws Exception {
        Map<String, Method> methods = Map.ofEntries(
                Map.entry("instancePosition", Position.class.getMethod("self")),
                Map.entry("manager", Position.class.getMethod("manager")),
                Map.entry("universe", Universe.class.getMethod("self")),
                Map.entry("timescale", Position.class.getMethod("timescale")),
                Map.entry("ticks", Position.class.getMethod("ticks")),
                Map.entry("time", Position.class.getMethod("date")),
                Map.entry("duration", CruiseBridgeTest.class.getMethod("duration", Double.class)),
                Map.entry("init", Position.class.getMethod("init", Universe.class, Frame.class, PV.class)),
                Map.entry("frame", Position.class.getMethod("frame")),
                Map.entry("frameName", Frame.class.getMethod("name")),
                Map.entry("frameByName", Universe.class.getMethod("byName", String.class)),
                Map.entry("transform", Frame.class.getMethod("transform", Frame.class, Double.class)),
                Map.entry("transformVector", Transform.class.getMethod("vector", V.class)),
                Map.entry("orbit", Position.class.getMethod("orbit")),
                Map.entry("orbitPv", PV.class.getMethod("pv", Double.class, Frame.class)),
                Map.entry("pvPosition", PV.class.getMethod("location")),
                Map.entry("velocity", HasVelocity.class.getMethod("speed")),
                Map.entry("frameId", Universe.class.getMethod("id", String.class)),
                Map.entry("planet", Universe.class.getMethod("planet", int.class)),
                Map.entry("planetPv", Body.class.getMethod("pv", Double.class, Frame.class)),
                Map.entry("planets", Universe.class.getMethod("bodies")),
                Map.entry("radius", Body.class.getMethod("radius")),
                Map.entry("dimension", Body.class.getMethod("dimension")),
                Map.entry("dimensionKey", Body.class.getMethod("key")),
                Map.entry("height", Body.class.getMethod("height")),
                Map.entry("planetPosition", Body.class.getMethod("location", Double.class, Frame.class)),
                Map.entry("extras", Body.class.getMethod("self")),
                Map.entry("star", Body.class.getMethod("star")),
                Map.entry("transfer", Body.class.getMethod("self")),
                Map.entry("landable", Body.class.getMethod("landable")),
                Map.entry("planetTree", Body.class.getMethod("tree")),
                Map.entry("treeName", Body.class.getMethod("name")),
                Map.entry("rotation", Body.class.getMethod("rotation", Double.class)),
                Map.entry("inverse", Body.class.getMethod("inverse", V.class)),
                Map.entry("sphere", Universe.class.getMethod("sphere")),
                Map.entry("x", V.class.getMethod("x")),
                Map.entry("y", V.class.getMethod("y")),
                Map.entry("z", V.class.getMethod("z")));
        var constructor = apiType.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        Object[] arguments = Arrays.stream(apiType.getRecordComponents()).map(component -> switch (component.getName()) {
            case "vector" -> vectorConstructor();
            case "coordinates" -> coordinatesConstructor();
            default -> methods.get(component.getName());
        }).toArray();
        return constructor.newInstance(arguments);
    }

    private static Object vectorConstructor() {
        try { return V.class.getConstructor(double.class, double.class, double.class); }
        catch (NoSuchMethodException e) { throw new AssertionError(e); }
    }

    private static Object coordinatesConstructor() {
        try { return PV.class.getConstructor(Double.class, V.class, V.class); }
        catch (NoSuchMethodException e) { throw new AssertionError(e); }
    }

    public record V(double x, double y, double z) {}
    public interface HasVelocity { V speed(); }
    public record Frame(String name) {
        public Transform transform(Frame output, Double date) { return new Transform(); }
    }
    public static class Transform { public V vector(V v) { return v; } }
    public record PV(Double date, V location, V speed, boolean predictNative) implements HasVelocity {
        public PV(Double date, V location, V speed) { this(date, location, speed, false); }
        public PV pv(Double date, Frame frame) {
            double dt = predictNative ? date - this.date : 0;
            return new PV(date, new V(location.x + speed.x * dt, location.y + speed.y * dt,
                    location.z + speed.z * dt), speed);
        }
    }

    public static class Position implements CruiseAccess, HasVelocity {
        final CruiseState state = new CruiseState();
        final Universe universe = new Universe();
        V location = new V(-1_000_000, 0, 0);
        V speed = new V(100, 0, 0);
        long ticks;
        int clock = 1;
        boolean predictNative;
        public Position() {
            state.enabled = true;
            state.factor = 1000;
            state.anchor = "departure";
            state.courseTarget = "test:gas_giant";
            state.universe = universe;
            Universe.current = universe;
        }
        public CruiseState morecosmonautics$cruise() { return state; }
        public Position self() { return this; }
        public Universe manager() { return universe; }
        public int timescale() { return clock; }
        public long ticks() { return ticks; }
        public Double date() { return ticks / 20.0; }
        public Frame frame() { return new Frame("gas_giant"); }
        public PV orbit() { return new PV(date(), location, speed, predictNative); }
        public void init(Universe universe, Frame frame, PV coordinates) {
            location = coordinates.location;
            speed = coordinates.speed;
        }
        public V location() { return location; }
        public V speed() { return speed; }
    }

    public static class Universe {
        static Universe current;
        boolean sphere = true;
        final Body giant = new Body("gas_giant", new V(0, 0, 0));
        final Body departure = new Body("departure", new V(-100_000_000, 0, 0));
        public Universe self() { return this; }
        public Optional<Frame> byName(String name) { return Optional.of(new Frame(name)); }
        public OptionalInt id(String name) { return OptionalInt.of(name.equals("departure") ? 1 : 0); }
        public Body planet(int id) { return id == 1 ? departure : giant; }
        public List<Body> bodies() { return List.of(giant, departure); }
        public static boolean sphere() { return current.sphere; }
    }

    public static class Body implements HasVelocity {
        final String name;
        V location;
        V velocity = new V(0, 0, 0);
        public Body(String name, V location) { this.name = name; this.location = location; }
        public Body pv(Double date, Frame frame) { return this; }
        public V speed() { return velocity; }
        public double radius() { return 1000; }
        public Body dimension() { return this; }
        public ResourceKey<Level> key() { return ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("test:" + name)); }
        public int height() { return 2000; }
        public V location(Double date, Frame frame) { return location; }
        public Body self() { return this; }
        public boolean star() { return false; }
        public boolean landable() { return name.equals("departure"); }
        public Body tree() { return this; }
        public String name() { return name; }
        public Body rotation(Double date) { return this; }
        public V inverse(V vector) { return vector; }
    }
}
