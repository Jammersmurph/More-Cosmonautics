package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.navigation.NavigationReadout;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapBody;
import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Read-only map telemetry from one synchronized sample; never uses camera facing. */
public final class MapShipTooltip {
    private MapShipTooltip() {}

    public static Component text(StarMapData.Snapshot snapshot, ResourceLocation selection,
            Function<StarMapBody, String> displayName) {
        return text(snapshot, selection, displayName, true);
    }

    public static Component text(StarMapData.Snapshot snapshot, ResourceLocation selection,
            Function<StarMapBody, String> displayName, boolean details) {
        var lines = new ArrayList<Component>();
        if (details) lines.add(line("map_ship_title"));
        var motion = snapshot.motion();
        var flight = snapshot.flight();
        if (motion != null && flight != null) {
            double speed = Math.hypot(Math.hypot(motion.x(), motion.y()), motion.z())
                    * Math.abs((double) flight.timescale());
            lines.add(line(details ? "map_ship_speed" : "map_ship_speed_short", NavigationReadout.speed(speed),
                    flight.cruise().map(io.github.jammersmurph.morecosmonautics.compat.CruiseBridge.Readout::anchor).orElse("departure")));
        } else {
            lines.add(line("motion_unavailable"));
        }

        StarMapBody target = snapshot.bodies().stream()
                .filter(body -> selection != null && selection.equals(body.dimension())).findFirst().orElse(null);
        if (target == null || snapshot.observer() == null) {
            lines.add(line("map_ship_no_target"));
        } else {
            lines.add(line("map_ship_target", displayName.apply(target)));
            var here = snapshot.observer();
            double dx = target.position().x() - here.x(), dy = target.position().y() - here.y(),
                    dz = target.position().z() - here.z();
            lines.add(line(details ? "map_ship_distance" : "map_ship_distance_short", NavigationReadout.distance(here.distance(target.position()))));
            var targetVelocity = flight == null ? null : flight.targetVelocities().get(selection);
            var measured = targetVelocity == null ? java.util.Optional.<NavigationReadout.Motion>empty()
                    : NavigationReadout.measure(dx, dy, dz, flight.velocity().x(), flight.velocity().y(),
                            flight.velocity().z(), targetVelocity.x(), targetVelocity.y(), targetVelocity.z(),
                            flight.timescale());
            if (measured.isPresent()) {
                double closing = measured.get().closingMetersPerSecond();
                if (details) lines.add(line("map_ship_closing", (closing > 0 ? "+" : "") + NavigationReadout.speed(closing)));
                var eta = NavigationReadout.etaSeconds(measured.get().distanceMeters(),
                        measured.get().closingMetersPerSecond());
                lines.add(eta.isPresent() ? line(details ? "map_ship_eta" : "map_ship_eta_short", NavigationReadout.duration(eta.getAsDouble()))
                        : line("map_ship_not_approaching"));
            } else {
                lines.add(line("map_ship_eta_unavailable"));
            }
        }
        if (flight != null) {
            if (flight.cruise().isPresent()) {
                var cruise = flight.cruise().get();
                if (details && !cruise.reason().equals("course_conflict")) {
                    lines.add(cruise.target().isEmpty() ? line("map_ship_course_none")
                            : line("map_ship_course", cruise.target()));
                }
                lines.add(line("map_ship_compression", String.format(Locale.ROOT, "%.1f", cruise.activeFactor())));
                if (details || cruise.activeFactor() <= 1) lines.add(line("map_ship_compression_" + cruise.reason(), cruise.body()));
                if (Double.isFinite(cruise.courseErrorDegrees())) {
                    lines.add(line("map_ship_course_error", String.format(Locale.ROOT, "%.1f", cruise.courseErrorDegrees())));
                }
                if (details && !cruise.reason().equals("no_reference")) lines.add(line("cruise_physical",
                        NavigationReadout.speed(cruise.physicalSpeed())));
            } else {
                lines.add(line("map_ship_compression_" + flight.compressionStatus()));
            }
        }
        lines.add(line(details ? "map_ship_eta_hint" : "map_ship_details_hint"));
        var result = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) result.append("\n");
            result.append(lines.get(i));
        }
        return result;
    }

    private static Component line(String key, Object... values) {
        return Component.translatable("gui.morecosmonautics.chart." + key, values);
    }
}
