package io.github.jammersmurph.morecosmonautics.client;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HologramTelemetryTest {
    @Test
    void normalDisplayContainsOnlyLiveDistanceAndNeverRequiresVelocityIntegration() {
        var lines = HologramTelemetry.read(null, null, null, null, 3000, 4000, 0, false);
        assertEquals(1, lines.size());
        assertEquals(Component.translatable("gui.morecosmonautics.chart.motion_range", "5.0 km"), lines.getFirst());
        var moved = HologramTelemetry.read(null, null, null, null, 0, 4000, 0, false);
        assertEquals(Component.translatable("gui.morecosmonautics.chart.motion_range", "4.0 km"), moved.getFirst());
    }

    @Test
    void debugFailureAddsDiagnosticWithoutHidingTheDistance() {
        var lines = HologramTelemetry.read(null, null, null, null, 3000, 4000, 0, true);
        assertEquals(2, lines.size());
        assertEquals(Component.translatable("gui.morecosmonautics.chart.motion_range", "5.0 km"), lines.getFirst());
        assertEquals(Component.translatable("gui.morecosmonautics.chart.motion_unavailable"), lines.get(1));
    }

    @Test
    void badRangeIsUnavailableNotAnInventedDistanceOrEta() {
        var lines = HologramTelemetry.read(null, null, null, null, Double.NaN, 0, 0, false);
        assertEquals(1, lines.size());
        assertEquals(Component.translatable("gui.morecosmonautics.chart.distance_unavailable"), lines.getFirst());
    }
}
