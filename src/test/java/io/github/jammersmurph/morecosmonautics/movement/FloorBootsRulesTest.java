package io.github.jammersmurph.morecosmonautics.movement;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloorBootsRulesTest {
    @Test
    void onlyThePoweredShipsLocalUpFaceCanGrip() {
        UUID ship = UUID.randomUUID();
        for (Direction face : Direction.values()) {
            assertEquals(face == Direction.UP, FloorBootsRules.grips(ship, ship, face), face.toString());
        }
    }

    @Test
    void otherShipsTerrainAndUnknownOwnersNeverBecomeMagnetic() {
        UUID ship = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        for (Direction face : Direction.values()) {
            assertFalse(FloorBootsRules.grips(ship, other, face));
            assertFalse(FloorBootsRules.grips(ship, null, face));
            assertFalse(FloorBootsRules.grips(null, ship, face));
            assertFalse(FloorBootsRules.grips(null, null, face));
        }
        assertFalse(FloorBootsRules.grips(ship, ship, null));
    }

    @Test
    void floorBootsUseNativeApisAndSynchronizedAuthorityNotClientCompartmentQueries() throws Exception {
        Path root = Path.of("src/main/java/io/github/jammersmurph/morecosmonautics");
        String boots = Files.readString(root.resolve("client/FloorBoots.java"));
        assertTrue(boots.contains("addBootsSource"));
        assertTrue(boots.contains("addBootsSurfaceFilter"));
        assertTrue(boots.contains("SpaceMovement.usesShipGravity"));
        assertTrue(boots.contains("morecosmonautics$gravityShip"));
        assertTrue(boots.contains("handle.releaseBoots()"));
        for (String forbidden : new String[]{"DeepAirGravity", "LifeSupportStatus", "setDeltaMovement",
                "setPos(", "setTilt(", "Config.MAGNETIC"}) {
            assertFalse(boots.contains(forbidden), forbidden);
        }
        String tilt = Files.readString(root.resolve("client/PlayerTiltBridge.java"));
        assertTrue(tilt.contains("PlayerTiltGravity.prefersFloorBoots(player)"));
        String synced = Files.readString(root.resolve("mixin/PlayerGravityStateMixin.java"));
        assertTrue(synced.contains("EntityDataSerializers.OPTIONAL_UUID"));
    }

    @Test
    void tiltedLaddersRetainTheShipFrameWithoutReenablingBootsOrAddedGravity() throws Exception {
        Path root = Path.of("src/main/java/io/github/jammersmurph/morecosmonautics");
        String movement = Files.readString(root.resolve("movement/SpaceMovement.java"));
        assertTrue(movement.contains("return usesShipFrame(player) && !player.onClimbable();"));
        String frameGate = movement.substring(movement.indexOf("public static boolean usesShipFrame"),
                movement.indexOf("public static void resolveCollision"));
        assertFalse(frameGate.contains("onClimbable"));
        assertTrue(frameGate.contains("hasArtificialGravity(player)"));
        assertTrue(frameGate.contains("morecosmonautics$shipGravityEnabled()"));
        String tilt = Files.readString(root.resolve("client/PlayerTiltBridge.java"));
        assertTrue(tilt.contains("boolean climbing = SpaceMovement.usesShipFrame(player) && player.onClimbable();"));
        assertTrue(tilt.contains("if (!climbing && (PlayerTiltGravity.prefersFloorBoots"));
        assertTrue(tilt.contains(".withFree(true).withHitbox(true).withCamera(true)"));
        assertFalse(tilt.contains("setDeltaMovement"));
        assertFalse(tilt.contains("setPos("));
        String boots = Files.readString(root.resolve("client/FloorBoots.java"));
        assertTrue(boots.contains("SpaceMovement.usesShipGravity(player)"));
        assertFalse(boots.contains("SpaceMovement.usesShipFrame(player)"));
    }
}
