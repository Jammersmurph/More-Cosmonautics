package io.github.jammersmurph.morecosmonautics.brake;

import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrbitalBrakeRecipeGateTest {
    @Test
    void craftingRemainsEnabledByDefaultAndSwitchRequiresWorldRestart() {
        assertTrue(NavigationSettings.ENABLE_ORBITAL_BRAKE_RECIPE.getDefault());
        assertSame(NavigationSettings.ENABLE_ORBITAL_BRAKE_RECIPE,
                NavigationSettings.SPEC.getValues().get("enableOrbitalBrakeRecipe"));
        ModConfigSpec.ValueSpec value = NavigationSettings.SPEC.getSpec().get("enableOrbitalBrakeRecipe");
        assertEquals(ModConfigSpec.RestartType.WORLD, value.restartType());
    }

    @Test
    void falseRemovesBrakeProductionOnlyAndTrueRetainsIt() {
        assertTrue(OrbitalBrakeRecipeGate.removeRecipe(false, "morecosmonautics:orbital_brake"));
        assertFalse(OrbitalBrakeRecipeGate.removeRecipe(true, "morecosmonautics:orbital_brake"));
        for (String other : new String[]{"", "minecraft:stone", "rocketnautics:magnetic_stabilizer",
                "rocketnautics:rcs_thruster", "create:redstone_link", "other:orbital_brake", null}) {
            assertFalse(OrbitalBrakeRecipeGate.removeRecipe(false, other));
        }
    }

    @Test
    void filteringRunsAtStartupAndReloadSyncWithoutChangingCreativeOrOperation() throws Exception {
        Path java = Path.of("src/main/java/io/github/jammersmurph/morecosmonautics");
        String registration = Files.readString(java.resolve("MoreCosmonautics.java"));
        assertTrue(registration.contains("OrbitalBrakeRecipeGate::starting"));
        assertTrue(registration.contains("OrbitalBrakeRecipeGate::datapackSync"));
        String gate = Files.readString(java.resolve("brake/OrbitalBrakeRecipeGate.java"));
        assertTrue(gate.contains("getResultItem(server.registryAccess())"));
        assertTrue(gate.contains("manager.replaceRecipes(retained)"));
        assertFalse(gate.contains("event.remove"));
        for (String path : new String[]{"brake/BrakeBlocks.java", "brake/OrbitalBrakeBlockEntity.java",
                "brake/OrbitalBrakeController.java"}) {
            String code = Files.readString(java.resolve(path));
            assertFalse(code.contains("ENABLE_ORBITAL_BRAKE_RECIPE"), path);
            assertFalse(code.contains("OrbitalBrakeRecipeGate"), path);
        }
    }
}
