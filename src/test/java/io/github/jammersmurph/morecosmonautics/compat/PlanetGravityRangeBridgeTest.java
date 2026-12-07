package io.github.jammersmurph.morecosmonautics.compat;

import com.electronwill.nightconfig.core.CommentedConfig;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlanetGravityRangeBridgeTest {
    @Test
    void rangeLimitDefaultsOnAndNeedsNoRestart() {
        assertTrue(NavigationSettings.LIMIT_PLANETARY_GRAVITY_RANGE.getDefault());
        assertSame(NavigationSettings.LIMIT_PLANETARY_GRAVITY_RANGE,
                NavigationSettings.SPEC.getValues().get("limitPlanetaryGravityRange"));
        ModConfigSpec.ValueSpec spec = NavigationSettings.SPEC.getSpec().get("limitPlanetaryGravityRange");
        assertEquals(ModConfigSpec.RestartType.NONE, spec.restartType());
    }

    @Test
    void liveToggleRestoresUntouchedNativeSourcesThenReenablesFiltering() throws Exception {
        CommentedConfig config = CommentedConfig.inMemory();
        NavigationSettings.SPEC.correct(config);
        var loaded = Class.forName("net.neoforged.fml.config.LoadedConfig")
                .getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        loaded.setAccessible(true);
        var api = PlanetGravityRangeBridge.class.getDeclaredField("api");
        var failed = PlanetGravityRangeBridge.class.getDeclaredField("failed");
        api.setAccessible(true);
        failed.setAccessible(true);
        Object previousApi = api.get(null);
        boolean previousFailed = failed.getBoolean(null);
        NavigationSettings.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) loaded.newInstance(config, null, null));
        try {
            var methods = Map.ofEntries(
                    Map.entry("planet", Universe.class.getMethod("planet", int.class)),
                    Map.entry("id", Source.class.getMethod("id")),
                    Map.entry("relative", Source.class.getMethod("relative", Double.class, V.class, Object.class)),
                    Map.entry("date", Coordinates.class.getMethod("date")),
                    Map.entry("position", Coordinates.class.getMethod("position")),
                    Map.entry("sphere", Universe.class.getMethod("sphere")),
                    Map.entry("extras", Body.class.getMethod("self")),
                    Map.entry("star", Body.class.getMethod("star")),
                    Map.entry("dimension", Body.class.getMethod("self")),
                    Map.entry("transfer", Body.class.getMethod("self")),
                    Map.entry("landable", Body.class.getMethod("landable")),
                    Map.entry("radius", Body.class.getMethod("radius")),
                    Map.entry("height", Body.class.getMethod("height")),
                    Map.entry("x", V.class.getMethod("x")),
                    Map.entry("y", V.class.getMethod("y")),
                    Map.entry("z", V.class.getMethod("z")));
            var ctor = api.getType().getDeclaredConstructors()[0];
            ctor.setAccessible(true);
            api.set(null, ctor.newInstance(Arrays.stream(api.getType().getRecordComponents())
                    .map(component -> methods.get(component.getName())).toArray()));
            failed.setBoolean(null, false);
            var near = new Source(0, new V(12_999, 0, 0));
            var distant = new Source(0, new V(13_001, 0, 0));
            var star = new Source(1, new V(1_000_000, 0, 0));
            var sources = List.of(near, distant, star);
            var universe = new Universe();
            var coordinates = new Coordinates(0.0, new V(0, 0, 0));
            assertEquals(List.of(near, star),
                    PlanetGravityRangeBridge.candidates(sources, coordinates, null, universe));

            NavigationSettings.LIMIT_PLANETARY_GRAVITY_RANGE.set(false);
            assertSame(sources, PlanetGravityRangeBridge.candidates(sources, coordinates, null, universe));
            // Disabled mode must not resolve or touch native objects at all.
            api.set(null, null);
            assertSame(sources, PlanetGravityRangeBridge.candidates(sources, null, null, null));
            assertNull(api.get(null));
            assertFalse(failed.getBoolean(null));

            api.set(null, ctor.newInstance(Arrays.stream(api.getType().getRecordComponents())
                    .map(component -> methods.get(component.getName())).toArray()));
            NavigationSettings.LIMIT_PLANETARY_GRAVITY_RANGE.set(true);
            assertEquals(List.of(near, star),
                    PlanetGravityRangeBridge.candidates(sources, coordinates, null, universe));
            assertFalse(failed.getBoolean(null));
        } finally {
            api.set(null, previousApi);
            failed.setBoolean(null, previousFailed);
            NavigationSettings.SPEC.acceptConfig(null);
        }
    }

    public record V(double x, double y, double z) {}
    public record Coordinates(Double date, V position) {}
    public record Source(int id, V displacement) {
        public V relative(Double date, V position, Object frame) { return displacement; }
    }
    public static class Universe {
        public Body planet(int id) { return new Body(id == 1); }
        public static boolean sphere() { return true; }
    }
    public record Body(boolean star) {
        public Body self() { return this; }
        public boolean landable() { return true; }
        public double radius() { return 1000; }
        public int height() { return 2000; }
    }
}
