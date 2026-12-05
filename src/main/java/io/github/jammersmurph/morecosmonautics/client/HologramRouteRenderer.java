package io.github.jammersmurph.morecosmonautics.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.navigation.ChartRoute;
import io.github.jammersmurph.morecosmonautics.navigation.RouteGeometry;
import io.github.jammersmurph.morecosmonautics.movement.SpaceRules;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3f;

/** Independent bearing overlay in the native hologram's exact pose, date, frame and scale. */
public final class HologramRouteRenderer {
    private static Api api;
    private static boolean failed;

    private HologramRouteRenderer() {}

    public static void render(BlockEntity table, Object observer, Object frame, Object universe,
            Object date, double metersPerBlock, double rangeMeters,
            PoseStack poses, MultiBufferSource buffers) {
        if (failed) return;
        var selected = ChartRoute.read(table);
        if (selected.isEmpty()) return;
        try {
            if (api == null) api = resolve();
            Object planet = api.byDimension.invoke(universe, ResourceKey.create(Registries.DIMENSION, selected.get()));
            if (planet == null) return; // Removed datapack planet: no misleading stale line.
            Object target = api.position.invoke(planet, date, frame);
            double dx = (double) api.x.invoke(target) - (double) api.x.invoke(observer);
            double dy = (double) api.y.invoke(target) - (double) api.y.invoke(observer);
            double dz = (double) api.z.invoke(target) - (double) api.z.invoke(observer);
            boolean deepSpace = table.getLevel() == null
                    || SpaceRules.isDeepSpace(table.getLevel().dimension().location().toString());
            boolean departure = !deepSpace && !selected.get().equals(table.getLevel().dimension().location());
            var guide = RouteGeometry.forCourse(deepSpace, departure, dx, dy, dz, metersPerBlock, rangeMeters / metersPerBlock);
            if (guide.isEmpty()) return;
            String name = (String) api.name.invoke(api.planetFrame.invoke(planet));
            double planetRadius = (double) api.radius.invoke(planet) / metersPerBlock;
            draw(guide.get(), name, rangeMeters / metersPerBlock, planetRadius, departure, poses, buffers);
            drawReadout(HologramTelemetry.read(table, planet, date, frame, dx, dy, dz,
                            Minecraft.getInstance().getDebugOverlay().showDebugScreen()),
                    rangeMeters / metersPerBlock, poses, buffers);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true;
            MoreCosmonautics.LOGGER.warn(
                    "Hologram course overlay unavailable; native hologram remains unchanged", error);
        }
    }

    private static void draw(RouteGeometry.Guide guide, String name, double radius, double planetRadius, boolean departure,
            PoseStack poses, MultiBufferSource buffers) {
        Vector3f end = new Vector3f((float) guide.x(), (float) guide.y(), (float) guide.z());
        Vector3f direction = new Vector3f(end).normalize();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (int i = 0; i < 24; i++) {
            // Separate segments, not lineStrip: never join to native orbit/velocity lines.
            segment(lines, poses, new Vector3f(end).mul(i / 24f),
                    new Vector3f(end).mul((i + 0.65f) / 24f));
        }
        Vector3f side = new Vector3f(direction).cross(
                Math.abs(direction.y) < 0.9 ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)).normalize();
        float marker = (float) Math.min(0.14, radius * 0.065);
        float ringRadius = guide.offChart() || !Double.isFinite(planetRadius) ? marker
                : (float) Math.max(marker, Math.min(radius * 0.8, planetRadius * 1.08));
        Vector3f back = new Vector3f(end).fma(-marker * 2, direction);
        segment(lines, poses, end, new Vector3f(back).fma(marker, side));
        segment(lines, poses, end, new Vector3f(back).fma(-marker, side));
        Vector3f up = new Vector3f(direction).cross(side).normalize();
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI * 2 / 32;
            double b = (i + 1) * Math.PI * 2 / 32;
            Vector3f start = new Vector3f(end).fma(ringRadius * (float) Math.cos(a), side)
                    .fma(ringRadius * (float) Math.sin(a), up);
            Vector3f stop = new Vector3f(end).fma(ringRadius * (float) Math.cos(b), side)
                    .fma(ringRadius * (float) Math.sin(b), up);
            segment(lines, poses, start, stop);
        }
        poses.pushPose();
        try {
            var minecraft = Minecraft.getInstance();
            poses.translate(end.x, end.y + ringRadius * 1.5, end.z);
            poses.mulPose(minecraft.gameRenderer.getMainCamera().rotation());
            float size = (float) Math.min(0.018, radius * 0.008);
            poses.scale(size, -size, size);
            Component label = Component.translatable(departure ? "gui.morecosmonautics.chart.route_departure" : guide.offChart()
                    ? "gui.morecosmonautics.chart.route_edge" : "gui.morecosmonautics.chart.route_target", name);
            minecraft.font.drawInBatch(label, -minecraft.font.width(label) / 2f, 0,
                    0xff55eeff, false, poses.last().pose(), buffers,
                    Font.DisplayMode.NORMAL, 0x60001122, LightTexture.FULL_BRIGHT);
        } finally {
            poses.popPose();
        }
    }

    private static void segment(VertexConsumer lines, PoseStack poses, Vector3f start, Vector3f end) {
        Vector3f normal = new Vector3f(end).sub(start);
        if (normal.lengthSquared() < 1e-16f) return;
        normal.normalize();
        lines.addVertex(poses.last(), start.x, start.y, start.z).setColor(0xf233f2ff)
                .setNormal(poses.last(), normal.x, normal.y, normal.z);
        lines.addVertex(poses.last(), end.x, end.y, end.z).setColor(0xf233f2ff)
                .setNormal(poses.last(), normal.x, normal.y, normal.z);
    }

    private static void drawReadout(List<Component> readout, double radius,
            PoseStack poses, MultiBufferSource buffers) {
        var minecraft = Minecraft.getInstance();
        int width = readout.stream().mapToInt(minecraft.font::width).max().orElse(1);
        float size = (float) Math.min(0.018, radius * 1.8 / Math.max(1, width));
        poses.pushPose();
        try {
            poses.translate(0, -radius * 0.6, 0);
            poses.mulPose(minecraft.gameRenderer.getMainCamera().rotation());
            poses.scale(size, -size, size);
            for (int i = 0; i < readout.size(); i++) {
                Component text = readout.get(i);
                minecraft.font.drawInBatch(text, -minecraft.font.width(text) / 2f, i * 10,
                        0xffddfaff, false, poses.last().pose(), buffers,
                        Font.DisplayMode.NORMAL, 0x99001122, LightTexture.FULL_BRIGHT);
            }
        } finally {
            poses.popPose();
        }
    }

    private static Api resolve() throws ReflectiveOperationException {
        Class<?> universe = Class.forName("dev.devce.rocketnautics.content.orbit.universe.UniverseDefinition");
        Class<?> planet = Class.forName("dev.devce.rocketnautics.content.orbit.universe.CubePlanet");
        Class<?> date = Class.forName("dev.devce.rocketnautics.shaded.orekit.time.AbsoluteDate");
        Class<?> frame = Class.forName("dev.devce.rocketnautics.shaded.orekit.frames.Frame");
        Method position = planet.getMethod("getPosition", date, frame);
        Class<?> vector = position.getReturnType();
        Method planetFrame = planet.getMethod("frame");
        return new Api(universe.getMethod("getPlanetByDimension", ResourceKey.class), position,
                vector.getMethod("getX"), vector.getMethod("getY"), vector.getMethod("getZ"),
                planetFrame, planetFrame.getReturnType().getMethod("getName"), planet.getMethod("radius"));
    }

    private record Api(Method byDimension, Method position, Method x, Method y, Method z,
                       Method planetFrame, Method name, Method radius) {}
}
