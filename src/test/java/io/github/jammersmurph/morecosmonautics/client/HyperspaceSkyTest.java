package io.github.jammersmurph.morecosmonautics.client;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HyperspaceSkyTest {
    @Test
    void experimentalSkyDefaultsOffWithItsOwnClientToggle() {
        assertFalse(ClientSettings.EXPERIMENTAL_HYPERSPACE_SKY.getDefault());
        assertSame(ClientSettings.EXPERIMENTAL_HYPERSPACE_SKY,
                ClientSettings.SPEC.getValues().get("experimentalHyperspaceSky"));
    }

    @Test
    void screenReplacementMixinIsClientOnlyAndOptional() throws Exception {
        try (var stream = getClass().getResourceAsStream("/morecosmonautics.mixins.json")) {
            assertNotNull(stream);
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(json.getAsJsonArray("client").asList().stream()
                    .anyMatch(name -> name.getAsString().equals("client.HyperspaceScreenEffectMixin")));
            assertTrue(json.getAsJsonArray("mixins").asList().stream()
                    .noneMatch(name -> name.getAsString().contains("Hyperspace")));
        }
    }

    @Test
    void sphereHasNoAzimuthSeamAndBothPolesAreBright() {
        for (double polar : new double[]{0, 0.02, 0.7, Math.PI / 2, Math.PI}) {
            for (double time : new double[]{0, 2.5, 100}) {
                assertEquals(HyperspaceSkyMath.color(polar, 0, time),
                        HyperspaceSkyMath.color(polar, Math.PI * 2, time));
            }
        }
        for (double polar : new double[]{0, Math.PI}) {
            int color = HyperspaceSkyMath.color(polar, 0, 0);
            assertTrue((color >> 16 & 255) >= 190);
            assertTrue((color >> 8 & 255) >= 230);
        }
    }

    @Test
    void tunnelIsOpaqueBlueAndAnimatedWithoutFlashingWhite() {
        boolean animated = false;
        for (int i = 1; i < 100; i++) {
            double polar = Math.PI * i / 100;
            int color = HyperspaceSkyMath.color(polar, 1, 0);
            assertEquals(255, color >>> 24);
            assertTrue((color & 255) >= (color >> 16 & 255));
            animated |= color != HyperspaceSkyMath.color(polar, 1, 1);
        }
        assertTrue(animated);
    }
}
