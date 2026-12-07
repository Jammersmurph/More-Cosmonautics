package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.compat.CruiseBridge;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapBody;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapShipTooltipTest {
    private static final ResourceLocation TARGET = ResourceLocation.parse("test:target");

    @Test
    void hoverShowsSpeedDistanceAndClosingSpeedEtaWithoutRequiringDebug() {
        Component tooltip = MapShipTooltip.text(snapshot(100, 50), TARGET, StarMapBody::name);
        String text = tooltip.getString();
        assertTrue(text.contains("map_ship_speed"));
        assertTrue(text.contains("map_ship_distance"));
        // Inspect translation arguments directly; tests do not load client translations.
        assertEquals("2.0 min", contents(tooltip, "map_ship_eta").getArgs()[0]);
        assertEquals(1, contents(tooltip, "native_clock").getArgs()[0]);
        assertFalse(text.contains("compression"));
    }

    @Test
    void targetMotionCanMakeEtaUnavailableEvenWhenShipIsMovingTowardItsPosition() {
        String text = MapShipTooltip.text(snapshot(100, 150), TARGET, StarMapBody::name).getString();
        assertTrue(text.contains("map_ship_not_approaching"));
        assertFalse(text.contains("map_ship_eta\n"));
    }

    @Test
    void noSelectionRequestsATargetInsteadOfInventingDistanceOrEta() {
        String text = MapShipTooltip.text(snapshot(100, 0), null, StarMapBody::name).getString();
        assertTrue(text.contains("map_ship_no_target"));
        assertFalse(text.contains("map_ship_distance"));
        assertFalse(text.contains("map_ship_eta\n"));
    }

    @Test
    void compactTooltipKeepsTripEssentialsAndLeavesVerboseDiagnosticsForShift() {
        String text = MapShipTooltip.text(snapshot(100, 50), TARGET, StarMapBody::name, false).getString();
        assertTrue(text.contains("map_ship_speed_short"));
        assertTrue(text.contains("map_ship_distance_short"));
        assertTrue(text.contains("map_ship_eta_short"));
        assertTrue(text.contains("map_ship_details_hint"));
        assertFalse(text.contains("map_ship_closing"));
        assertFalse(text.contains("cruise_physical"));
        assertFalse(text.contains("map_ship_course_error"));
    }

    private static StarMapData.Snapshot snapshot(double speed, double targetSpeed) {
        var body = new StarMapBody("Target", "sol", TARGET, false,
                new StarMapBody.Point(6000, 0, 0), List.of());
        var velocity = new StarMapBody.Point(speed, 0, 0);
        var flight = new StarMapData.Flight(velocity, Map.of(TARGET,
                new StarMapBody.Point(targetSpeed, 0, 0)), 1,
                Optional.of(new CruiseBridge.Readout(speed, speed, "departure", TARGET.toString(), false, Double.NaN, 1)));
        return new StarMapData.Snapshot("sol", List.of(body), new StarMapBody.Point(0, 0, 0), velocity, flight);
    }

    private static TranslatableContents contents(Component tooltip, String suffix) {
        return tooltip.getSiblings().stream().map(Component::getContents)
                .filter(TranslatableContents.class::isInstance).map(TranslatableContents.class::cast)
                .filter(content -> content.getKey().equals("gui.morecosmonautics.chart." + suffix))
                .findFirst().orElseThrow();
    }
}
