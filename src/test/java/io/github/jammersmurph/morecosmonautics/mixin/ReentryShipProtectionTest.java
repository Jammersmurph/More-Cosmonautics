package io.github.jammersmurph.morecosmonautics.mixin;

import com.electronwill.nightconfig.core.CommentedConfig;
import io.github.jammersmurph.morecosmonautics.GameplaySettings;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import java.nio.file.Path;
import java.lang.reflect.Modifier;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.junit.jupiter.api.Assertions.*;

class ReentryShipProtectionTest {
    @Test
    void staticMixinHandlersArePrivateAsRequiredByMixin() {
        for (var method : ReentryDamageMixin.class.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers())) {
                assertTrue(Modifier.isPrivate(method.getModifiers()), method.toString());
            }
        }
    }

    @Test
    void shipDestructionFollowsLiveConfigWithoutRestart() throws ReflectiveOperationException {
        CommentedConfig config = CommentedConfig.inMemory();
        GameplaySettings.SPEC.correct(config);
        // FML seals ILoadedConfig; use its in-memory carrier, without file I/O
        // or a running game. The corrected config never needs saving.
        var constructor = Class.forName("net.neoforged.fml.config.LoadedConfig")
                .getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        constructor.setAccessible(true);
        GameplaySettings.SPEC.acceptConfig((IConfigSpec.ILoadedConfig)
                constructor.newInstance(config, null, null));
        var handler = ReentryDamageMixin.class.getDeclaredMethod(
                "morecosmonautics$protectShip", CallbackInfo.class);
        handler.setAccessible(true);
        try {
            CallbackInfo protectedShip = new CallbackInfo("damageRandomShipBlock", true);
            handler.invoke(null, protectedShip);
            assertTrue(protectedShip.isCancelled(), "Block removal/explosion must not run when disabled");

            GameplaySettings.DISABLE_REENTRY_DAMAGE.set(false);
            CallbackInfo nativeDamage = new CallbackInfo("damageRandomShipBlock", true);
            handler.invoke(null, nativeDamage);
            assertFalse(nativeDamage.isCancelled(), "Allow the native destruction method when enabled");

            GameplaySettings.DISABLE_REENTRY_DAMAGE.set(true);
            CallbackInfo protectedAgain = new CallbackInfo("damageRandomShipBlock", true);
            handler.invoke(null, protectedAgain);
            assertTrue(protectedAgain.isCancelled(), "Config is read on each attempt, not cached by the mixin");
        } finally {
            GameplaySettings.SPEC.acceptConfig(null);
        }
    }
}
