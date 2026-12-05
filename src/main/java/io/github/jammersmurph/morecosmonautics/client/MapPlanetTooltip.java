package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.navigation.NavigationReadout;
import io.github.jammersmurph.morecosmonautics.navigation.PlanetOption;
import io.github.jammersmurph.morecosmonautics.navigation.StarMapBody;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Compact live body facts; no guessed atmosphere, gravity, terrain or breathability. */
public final class MapPlanetTooltip {
    private MapPlanetTooltip() {}

    public static List<Component> lines(StarMapBody body, StarMapData.BodyInfo info, String shape,
            PlanetOption option, List<StarMapBody> bodies, StarMapBody.Point observer,
            Function<StarMapBody, String> name, boolean diagnostics) {
        var lines = new ArrayList<Component>();
        lines.add(Component.literal(name.apply(body)).withStyle(ChatFormatting.AQUA));
        StarMapBody parent = bodies.stream().filter(candidate -> candidate.name().equals(body.parent())).findFirst().orElse(null);
        String type = body.star() ? "star" : parent != null && !parent.star() ? "moon" : "planet";
        lines.add(text(type).withStyle(ChatFormatting.GRAY));
        if (parent != null) lines.add(text("parent", name.apply(parent)));
        if (info != null) {
            if (Double.isFinite(info.radius()) && info.radius() > 0)
                lines.add(text("radius", NavigationReadout.distance(info.radius())));
            if (Double.isFinite(info.parentDistance()))
                lines.add(text("orbit_distance", NavigationReadout.distance(info.parentDistance())));
            if (Double.isFinite(info.periodSeconds()) && info.periodSeconds() > 0)
                lines.add(text("period", NavigationReadout.duration(info.periodSeconds())));
        }
        if (!shape.isEmpty()) lines.add(text("shape", text(shape)));
        if (observer != null && observer.finite()) lines.add(text("range", NavigationReadout.distance(observer.distance(body.position()))));
        if (option != null) lines.add(text("transition", NavigationReadout.distance(option.transitionHeight())));
        else lines.add(text("not_landable").withStyle(ChatFormatting.DARK_GRAY));
        if (diagnostics) {
            if (body.dimension() != null) lines.add(Component.literal(body.dimension().toString()).withStyle(ChatFormatting.DARK_GRAY));
            lines.add(text("root_position", NavigationReadout.distance(body.position().x()),
                    NavigationReadout.distance(body.position().y()), NavigationReadout.distance(body.position().z()))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return List.copyOf(lines);
    }

    public static Component tooltip(List<Component> lines, boolean selectable) {
        var text = Component.empty();
        for (Component line : lines) {
            if (!text.getSiblings().isEmpty()) text.append("\n");
            text.append(line);
        }
        text.append("\n").append(Component.translatable("gui.morecosmonautics.chart."
                + (selectable ? "map_select_hint" : "map_inspect_hint")).withStyle(ChatFormatting.GRAY));
        return text;
    }

    private static net.minecraft.network.chat.MutableComponent text(String key, Object... values) {
        return Component.translatable("gui.morecosmonautics.planet." + key, values);
    }
}
