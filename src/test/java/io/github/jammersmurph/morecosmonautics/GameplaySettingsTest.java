package io.github.jammersmurph.morecosmonautics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GameplaySettingsTest {
    @Test
    void reentryDamageIsDisabledByDefaultAndExposedAsBooleanOption() {
        assertTrue(GameplaySettings.DISABLE_REENTRY_DAMAGE.getDefault());
        assertSame(GameplaySettings.DISABLE_REENTRY_DAMAGE,
                GameplaySettings.SPEC.getValues().get("disableReentryDamage"));
    }
}
