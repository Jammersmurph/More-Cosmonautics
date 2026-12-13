package io.github.jammersmurph.morecosmonautics.movement;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Source-level guard alongside the executable read-only bridge fixtures. */
class NativeTravelRetirementTest {
    private static final Path ROOT = Path.of("src/main/java/io/github/jammersmurph/morecosmonautics");

    @Test
    void retiredPhysicsImplementationsAndMixinRegistrationsStayAbsent() throws Exception {
        for (String name : List.of("CruiseMetric", "OffCourseBrake", "OrbitalHeightBand",
                "ShipThrustRules", "EngineImpulseTransfer", "EngineImpulseBatch",
                "TravelTimeControl", "TravelTimeScale", "TravelTimeState",
                "EngineOrbitLedger", "EngineOrbitTransfer", "ShipMotionRules")) {
            assertFalse(Files.exists(ROOT.resolve("movement/" + name + ".java")), name);
        }
        for (String name : List.of("CruiseEngineHandoff", "ShipThrustBoost", "TravelTimeBridge",
                "EngineOrbitHandoff", "ShipMotionBridge", "MagneticStabilizerBridge")) {
            assertFalse(Files.exists(ROOT.resolve("compat/" + name + ".java")), name);
        }
        String mixins = Files.readString(Path.of("src/main/resources/morecosmonautics.mixins.json"));
        for (String name : List.of("DeepSpaceInstanceTravelMixin", "DeepSpacePositionTimeMixin",
                "CosmonauticsShipThrustMixin", "CosmonauticsBoosterThrustMixin",
                "PropulsionShipThrustMixin", "CruiseEngineForceTotalMixin", "CosmonauticsEngineOrbitMixin",
                "CosmonauticsBoosterOrbitMixin", "PropulsionEngineOrbitMixin", "EngineOrbitForceTotalMixin",
                "MagneticStabilizerMixin")) {
            assertFalse(Files.exists(ROOT.resolve("mixin/" + name + ".java")), name);
            assertFalse(mixins.contains(name), name);
        }
        assertTrue(mixins.contains("DeepSpaceNavigationMixin"));
        assertTrue(mixins.contains("CompartmentFloorContactMixin"));
        assertTrue(mixins.contains("BrakeStoppedOrbitMixin"));
        String commands = Files.readString(ROOT.resolve("movement/SpaceMovement.java"));
        assertFalse(commands.contains("Commands.literal(\"brake\")"));
    }

    @Test
    void navigationBridgeAndHooksNeverWriteNativeMotionOrClocks() throws Exception {
        String bridge = Files.readString(ROOT.resolve("compat/CruiseBridge.java"));
        for (String forbidden : List.of("setTimescale", "setVelocity", "setLinearVelocity",
                "applyImpulse", "setPosition", "applyOrbitalImpulse", "\"init\"")) {
            assertFalse(bridge.contains(forbidden), forbidden);
        }
        String metadata = Files.readString(ROOT.resolve("mixin/DeepSpaceCruiseMixin.java"));
        assertFalse(metadata.contains("method = \"propagate\""));
        assertFalse(metadata.contains("method = \"getPosition"));
        String sampling = Files.readString(ROOT.resolve("mixin/DeepSpaceNavigationMixin.java"));
        assertFalse(sampling.contains("WrapOperation"));
        assertFalse(sampling.contains("cancellable = true"));
        assertTrue(sampling.contains("ShipCruiseBridge.refresh"));
    }
}
