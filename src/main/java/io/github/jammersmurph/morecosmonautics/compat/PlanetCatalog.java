package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.navigation.ChartRules;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** Reads the live, datapack-built universe on the server. Never caches planet data. */
public final class PlanetCatalog {
    private static Api api;

    private PlanetCatalog() {}

    @SuppressWarnings("unchecked")
    public static List<PlanetOption> discover(MinecraftServer server) {
        try {
            if (api == null) {
                Class<?> loader = Class.forName("dev.devce.rocketnautics.content.orbit.universe.UniverseLoader");
                Method loaded = loader.getMethod("getLoaded");
                Class<?> planet = Class.forName("dev.devce.rocketnautics.content.orbit.universe.CubePlanet");
                Class<?> dimension = planet.getMethod("linkedDimension").getReturnType();
                Method frame = planet.getMethod("frame");
                api = new Api(loader.getField("INSTANCE").get(null), loaded,
                        loaded.getReturnType().getMethod("getPlanets"), planet.getMethod("linkedDimension"),
                        frame, frame.getReturnType().getMethod("getName"),
                        dimension.getMethod("key"), dimension.getMethod("transitionHeight"));
            }
            Collection<?> planets = (Collection<?>) api.planets.invoke(api.loaded.invoke(api.loader));
            var options = new TreeMap<String, PlanetOption>();
            for (Object planet : planets) {
                Object data = api.dimension.invoke(planet);
                if (data == null) {
                    continue; // Stars and decorative bodies have no destination dimension.
                }
                ResourceKey<Level> key = (ResourceKey<Level>) api.key.invoke(data);
                if (server.getLevel(key) == null || key.location().toString().equals("rocketnautics:deep_space")) {
                    continue;
                }
                String name = (String) api.name.invoke(api.frame.invoke(planet));
                if (name.length() > 256) {
                    name = name.substring(0, 256);
                }
                options.putIfAbsent(key.location().toString(), new PlanetOption(key.location(), name,
                        (int) api.transition.invoke(data)));
            }
            return options.values().stream()
                    .sorted(Comparator.comparing(PlanetOption::name).thenComparing(p -> p.dimension().toString()))
                    .limit(ChartRules.MAX_PLANETS).toList();
        } catch (ReflectiveOperationException | LinkageError error) {
            MoreCosmonautics.LOGGER.error("Cannot read Cosmonautics planetary navigation catalog", error);
            throw new IllegalStateException("Planet catalog unavailable", error);
        }
    }

    private record Api(Object loader, Method loaded, Method planets, Method dimension, Method frame,
                       Method name, Method key, Method transition) {}
}
