package io.github.jammersmurph.morecosmonautics;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import io.github.jammersmurph.morecosmonautics.compat.DeepAirGravity;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import io.github.jammersmurph.morecosmonautics.client.ClientSettings;
import io.github.jammersmurph.morecosmonautics.compat.GravityCompartmentScanner;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.bus.api.IEventBus;
import io.github.jammersmurph.morecosmonautics.network.ViewNetworking;
import io.github.jammersmurph.morecosmonautics.compat.WarpDriveGate;
import io.github.jammersmurph.morecosmonautics.navigation.ChartMenus;
import io.github.jammersmurph.morecosmonautics.navigation.HologramNavigation;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import io.github.jammersmurph.morecosmonautics.network.ChartNetworking;

@Mod(MoreCosmonautics.MOD_ID)
public final class MoreCosmonautics {
    public static final String MOD_ID = "morecosmonautics";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MoreCosmonautics(ModContainer container, IEventBus modBus) {
        modBus.addListener(ViewNetworking::register);
        modBus.addListener(ChartNetworking::register);
        ChartMenus.MENUS.register(modBus);
        container.registerConfig(ModConfig.Type.CLIENT, ClientSettings.SPEC);
        container.registerConfig(ModConfig.Type.COMMON, GameplaySettings.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, NavigationSettings.SPEC);
        DeepAirGravity.initialize();
        NeoForge.EVENT_BUS.addListener(SpaceMovement::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(SpaceMovement::registerCommands);
        NeoForge.EVENT_BUS.addListener(HologramNavigation::interact);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            GravityCompartmentScanner.clear();
            ViewNetworking.clear();
            WarpDriveGate.clear();
        });
        LOGGER.info("More Cosmonautics loaded");
    }
}
