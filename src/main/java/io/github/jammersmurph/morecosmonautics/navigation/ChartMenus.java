package io.github.jammersmurph.morecosmonautics.navigation;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ChartMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MoreCosmonautics.MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<PlanetChartMenu>> PLANET_CHART =
            MENUS.register("planet_chart", () -> IMenuTypeExtension.create(PlanetChartMenu::new));

    private ChartMenus() {}
}
