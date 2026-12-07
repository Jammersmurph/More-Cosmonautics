package io.github.jammersmurph.morecosmonautics;

import org.junit.jupiter.api.Test;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import java.nio.file.Path;
import net.neoforged.neoforge.common.ModConfigSpec;

import static org.junit.jupiter.api.Assertions.*;

class GameplaySettingsTest {
    @Test
    void immediateMagneticStabilizationIsOptInAndLive() {
        assertFalse(GameplaySettings.MAGNETIC_STABILIZERS_HALT_ROTATION.getDefault());
        assertSame(GameplaySettings.MAGNETIC_STABILIZERS_HALT_ROTATION,
                GameplaySettings.SPEC.getValues().get("magneticStabilizersHaltRotation"));
        ModConfigSpec.ValueSpec value = GameplaySettings.SPEC.getSpec().get("magneticStabilizersHaltRotation");
        assertEquals(ModConfigSpec.RestartType.NONE, value.restartType());
    }

    @Test
    void reentryDamageIsDisabledByDefaultAndExposedAsBooleanOption() {
        assertTrue(GameplaySettings.DISABLE_REENTRY_DAMAGE.getDefault());
        assertSame(GameplaySettings.DISABLE_REENTRY_DAMAGE,
                GameplaySettings.SPEC.getValues().get("disableReentryDamage"));
    }

    @Test
    void floorAnchoringIsOptInAndDoesNotRequireWorldRestart() {
        assertFalse(GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.getDefault());
        assertSame(GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR,
                GameplaySettings.SPEC.getValues().get("anchorPlayerToSublevelFloor"));
        ModConfigSpec.ValueSpec value = GameplaySettings.SPEC.getSpec().get("anchorPlayerToSublevelFloor");
        assertEquals(ModConfigSpec.RestartType.NONE, value.restartType());
    }

    @Test
    void floorAnchorConfigCanBeEnabledAndDisabledLive() throws ReflectiveOperationException {
        CommentedConfig config = CommentedConfig.inMemory();
        GameplaySettings.SPEC.correct(config);
        var constructor = Class.forName("net.neoforged.fml.config.LoadedConfig")
                .getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        constructor.setAccessible(true);
        GameplaySettings.SPEC.acceptConfig((IConfigSpec.ILoadedConfig)
                constructor.newInstance(config, null, null));
        try {
            assertFalse(GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.get());
            GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.set(true);
            assertTrue(GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.get());
            GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.set(false);
            assertFalse(GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.get());
            assertFalse(GameplaySettings.MAGNETIC_STABILIZERS_HALT_ROTATION.get());
            GameplaySettings.MAGNETIC_STABILIZERS_HALT_ROTATION.set(true);
            assertTrue(GameplaySettings.MAGNETIC_STABILIZERS_HALT_ROTATION.get());
            GameplaySettings.MAGNETIC_STABILIZERS_HALT_ROTATION.set(false);
            assertFalse(GameplaySettings.MAGNETIC_STABILIZERS_HALT_ROTATION.get());
        } finally {
            GameplaySettings.SPEC.acceptConfig(null);
        }
    }
}
