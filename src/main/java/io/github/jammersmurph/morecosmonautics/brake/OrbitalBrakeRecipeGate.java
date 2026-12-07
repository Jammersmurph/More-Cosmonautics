package io.github.jammersmurph.morecosmonautics.brake;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/** Recipe-only server switch. Never hides, unregisters, disables or deletes the brake itself. */
public final class OrbitalBrakeRecipeGate {
    private OrbitalBrakeRecipeGate() {}

    public static boolean enabled() {
        return !NavigationSettings.SPEC.isLoaded() || NavigationSettings.ENABLE_ORBITAL_BRAKE_RECIPE.get();
    }

    public static boolean removeRecipe(boolean enabled, String resultItem) {
        return !enabled && "morecosmonautics:orbital_brake".equals(resultItem);
    }

    public static void starting(ServerStartingEvent event) { filterRecipes(event.getServer()); }
    public static void datapackSync(OnDatapackSyncEvent event) { filterRecipes(event.getPlayerList().getServer()); }

    private static void filterRecipes(MinecraftServer server) {
        if (enabled()) return;
        var manager = server.getRecipeManager();
        var recipes = manager.getRecipes();
        var retained = recipes.stream().filter(holder -> {
            ItemStack result = holder.value().getResultItem(server.registryAccess());
            String item = result.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(result.getItem()).toString();
            return !removeRecipe(false, item);
        }).toList();
        if (retained.size() != recipes.size()) {
            manager.replaceRecipes(retained);
            MoreCosmonautics.LOGGER.info("Orbital Brake is creative/commands-only: removed {} production recipe(s)",
                    recipes.size() - retained.size());
        }
    }
}
