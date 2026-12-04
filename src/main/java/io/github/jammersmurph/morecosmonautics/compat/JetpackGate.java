package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.movement.JetpackRules;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/** Server-synced feature switch; never unregister/delete existing saved items. */
public final class JetpackGate {
    private JetpackGate() {}

    public static boolean disabled() {
        return NavigationSettings.SPEC.isLoaded() && NavigationSettings.DISABLE_JETPACK.get();
    }

    public static boolean isJetpack(ItemStack stack) {
        return !stack.isEmpty() && JetpackRules.isJetpack(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    public static boolean blocked(ItemStack stack) { return disabled() && isJetpack(stack); }
    public static void attributes(ItemAttributeModifierEvent event) {
        if (blocked(event.getItemStack())) event.clearModifiers();
    }

    public static void creativeContents(BuildCreativeModeTabContentsEvent event) {
        if (!disabled()) return;
        var entries = new java.util.ArrayList<>(event.getParentEntries());
        entries.addAll(event.getSearchEntries());
        for (ItemStack stack : entries) {
            if (isJetpack(stack)) event.remove(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        }
    }

    public static void starting(ServerStartingEvent event) { filterRecipes(event.getServer()); }
    public static void datapackSync(OnDatapackSyncEvent event) { filterRecipes(event.getPlayerList().getServer()); }

    private static void filterRecipes(MinecraftServer server) {
        if (!disabled()) return;
        var manager = server.getRecipeManager();
        var recipes = manager.getRecipes();
        var retained = recipes.stream().filter(holder -> {
            if (JetpackRules.removeRecipe(true, holder.id().toString(), "")) return false;
            ItemStack output = holder.value().getResultItem(server.registryAccess());
            String item = output.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(output.getItem()).toString();
            return !JetpackRules.removeRecipe(true, holder.id().toString(), item);
        }).toList();
        if (retained.size() != recipes.size()) {
            manager.replaceRecipes(retained);
            MoreCosmonautics.LOGGER.info("Cosmonautics jetpack disabled: removed {} recipe(s)", recipes.size() - retained.size());
        }
    }
}
