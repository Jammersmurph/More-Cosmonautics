package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapBody;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapPlanetTooltipTest {
    private static final StarMapBody EARTH = new StarMapBody("earth", "sun", ResourceLocation.parse("minecraft:overworld"),
            false, new StarMapBody.Point(1000, 0, 0), List.of());
    private static final StarMapBody MOON = new StarMapBody("moon", "earth", ResourceLocation.parse("test:moon"),
            false, new StarMapBody.Point(1100, 10, 0), List.of());

    private static List<String> keys(List<Component> lines) {
        return lines.stream().filter(line -> line.getContents() instanceof TranslatableContents)
                .map(line -> ((TranslatableContents) line.getContents()).getKey()).toList();
    }

    @Test
    void moonFactsUseLiveDataAndKeepTechnicalIdsBehindShift() {
        var info = new StarMapData.BodyInfo(20, 100, 86400);
        var option = new PlanetOption(MOON.dimension(), "Moon", 20000);
        var lines = MapPlanetTooltip.lines(MOON, info, "cube", option, List.of(EARTH, MOON),
                EARTH.position(), StarMapBody::name, false);
        assertEquals(List.of("gui.morecosmonautics.planet.moon", "gui.morecosmonautics.planet.parent",
                "gui.morecosmonautics.planet.radius", "gui.morecosmonautics.planet.orbit_distance",
                "gui.morecosmonautics.planet.period", "gui.morecosmonautics.planet.shape",
                "gui.morecosmonautics.planet.range", "gui.morecosmonautics.planet.transition"), keys(lines));
        assertFalse(lines.stream().anyMatch(line -> line.getString().contains("test:moon")));
        var diagnostic = MapPlanetTooltip.lines(MOON, info, "cube", option, List.of(EARTH, MOON),
                EARTH.position(), StarMapBody::name, true);
        assertTrue(diagnostic.stream().anyMatch(line -> line.getString().equals("test:moon")));
        assertTrue(keys(diagnostic).contains("gui.morecosmonautics.planet.root_position"));
    }

    @Test
    void missingMetadataDoesNotInventRadiusPeriodOrShipPosition() {
        var lines = MapPlanetTooltip.lines(MOON, null, "", null, List.of(EARTH, MOON),
                null, StarMapBody::name, false);
        assertEquals(List.of("gui.morecosmonautics.planet.moon", "gui.morecosmonautics.planet.parent",
                "gui.morecosmonautics.planet.not_landable"), keys(lines));
    }
}
