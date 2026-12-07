package io.github.jammersmurph.morecosmonautics.warp;

import com.electronwill.nightconfig.core.CommentedConfig;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import java.nio.file.Path;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WarpArrivalTest {
    @Test
    void everyRegisteredHeightUsesTheConfiguredYWithoutChangingXZOrSavedVector() {
        for (double y : new double[]{-64, 0, 70, 1000.5, 1_000_000}) {
            var saved = new Vector3d(-19_100_000.5, y, 123.5);
            var result = WarpArrival.atHeight(saved, 1000);
            assertEquals(new Vector3d(saved.x, 1000, saved.z), result);
            assertEquals(y, saved.y);
            assertNotSame(saved, result);
        }
    }

    @Test
    void executionReadsTheLiveServerSettingRatherThanRecordedY() throws Exception {
        CommentedConfig config = CommentedConfig.inMemory();
        NavigationSettings.SPEC.correct(config);
        var ctor = Class.forName("net.neoforged.fml.config.LoadedConfig")
                .getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        ctor.setAccessible(true);
        NavigationSettings.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) ctor.newInstance(config, null, null));
        try {
            var point = new Vector3d(12.5, 64.5, -7.5);
            assertEquals(1000, WarpArrival.destination(point).y);
            NavigationSettings.CHART_ARRIVAL_HEIGHT.set(1500);
            assertEquals(new Vector3d(12.5, 1500, -7.5), WarpArrival.destination(point));
            assertEquals(64.5, point.y);
        } finally {
            NavigationSettings.SPEC.acceptConfig(null);
        }
    }

    @Test
    void bothCosmoWarpExecutionPathsOverrideOnlyTheTeleportArgument() throws Exception {
        for (String name : new String[]{"WarpDriveDepartureMixin", "TestDriveDepartureMixin"}) {
            String source = java.nio.file.Files.readString(Path.of(
                    "src/main/java/io/github/jammersmurph/morecosmonautics/mixin/" + name + ".java"));
            assertTrue(source.contains("@ModifyArg"));
            assertTrue(source.contains("WarpArrival.destination(destination)"));
            assertTrue(source.contains("index = 2"));
        }
    }
}
