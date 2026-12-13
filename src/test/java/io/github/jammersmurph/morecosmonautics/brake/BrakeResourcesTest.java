package io.github.jammersmurph.morecosmonautics.brake;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BrakeResourcesTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path JAVA = Path.of("src/main/java/io/github/jammersmurph/morecosmonautics");

    @Test
    void recipeHasFourRcsCornersFourStabilizerEdgesAndOneLink() throws Exception {
        var recipe = JsonParser.parseString(Files.readString(
                RESOURCES.resolve("data/morecosmonautics/recipe/orbital_brake.json"))).getAsJsonObject();
        assertEquals("minecraft:crafting_shaped", recipe.get("type").getAsString());
        var pattern = recipe.getAsJsonArray("pattern");
        assertEquals("RSR", pattern.get(0).getAsString());
        assertEquals("SLS", pattern.get(1).getAsString());
        assertEquals("RSR", pattern.get(2).getAsString());
        var key = recipe.getAsJsonObject("key");
        assertEquals("rocketnautics:rcs_thruster", key.getAsJsonObject("R").get("item").getAsString());
        assertEquals("rocketnautics:magnetic_stabilizer", key.getAsJsonObject("S").get("item").getAsString());
        assertEquals("create:redstone_link", key.getAsJsonObject("L").get("item").getAsString());
        assertEquals("morecosmonautics:orbital_brake",
                recipe.getAsJsonObject("result").get("id").getAsString());
        assertEquals(1, recipe.getAsJsonObject("result").get("count").getAsInt());
    }

    @Test
    void blockUsesNativeReceiverAndLiveNeighborSignalsWithoutEnergyOrPlayerControl() throws Exception {
        String entity = Files.readString(JAVA.resolve("brake/OrbitalBrakeBlockEntity.java"));
        assertTrue(entity.contains("LinkBehaviour.receiver"));
        assertTrue(entity.contains("getBestNeighborSignal"));
        assertTrue(entity.contains("getBlockEntity(worldPosition) == this"));
        assertTrue(entity.contains("wirelessPower = 0"));
        for (String forbidden : new String[]{"IEnergyStorage", "EnergyStorage", "setDeltaMovement", "setPos("})
            assertFalse(entity.contains(forbidden), forbidden);
        String controller = Files.readString(JAVA.resolve("brake/OrbitalBrakeController.java"));
        assertTrue(controller.contains("ShipCruiseBridge.containingShip(block)"));
        assertFalse(controller.contains("if (exclusive)"));
        assertTrue(controller.contains("brakeLocalBlock"));
        assertTrue(controller.contains("brakeOrbit"));
        assertFalse(controller.contains("setTimescale"));
        assertFalse(controller.contains("hasPermission"));
    }

    @Test
    void resourcesArePresentAndValidJson() throws Exception {
        for (String file : new String[]{
                "assets/morecosmonautics/models/block/orbital_brake.json",
                "assets/morecosmonautics/models/item/orbital_brake.json",
                "assets/morecosmonautics/blockstates/orbital_brake.json",
                "data/morecosmonautics/loot_table/blocks/orbital_brake.json",
                "data/morecosmonautics/advancement/recipes/redstone/orbital_brake.json",
                "data/minecraft/tags/block/mineable/pickaxe.json"}) {
            assertTrue(JsonParser.parseString(Files.readString(RESOURCES.resolve(file))).isJsonObject(), file);
        }
    }
}
