package io.github.jammersmurph.morecosmonautics.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.navigation.ChartOrbitCamera;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Quaterniondc;

/** Calls native public hologram rendering; never copies upstream meshes, textures, or caches. Client only. */
public final class ChartPlanetRenderer {
    private Api api;
    private boolean failed;
    private Object universe;
    private final Map<String, Object> bodies = new HashMap<>();
    private final Map<Integer, Long> requested = new HashMap<>();
    private long nextRequest;

    public record Appearance(boolean sphere, Quaternionf rotation) {}

    public Appearance appearance(String name, ChartOrbitCamera camera, float partialTick) {
        var rotation = new Quaternionf().rotateX((float) camera.pitch()).rotateY((float) camera.yaw());
        try {
            refresh();
            Object planet = bodies.get(name);
            if (planet == null) return null;
            Object date = api.date.invoke(null, partialTick);
            if (date == null) return null;
            var nativeRotation = (Quaterniondc) api.adapt.invoke(null, api.rotation.invoke(planet, date));
            rotation.mul(new Quaternionf(nativeRotation));
            return new Appearance("SPHERE".equals(((net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<?>)
                    api.shape).get().toString()), rotation);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            unavailable(error);
            return null;
        }
    }

    public double radius(String name) {
        try {
            refresh();
            Object planet = bodies.get(name);
            return planet == null ? 0 : (double) api.radius.invoke(planet);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            unavailable(error);
            return 0;
        }
    }

    /** False means native texture is loading/unavailable; the caller draws an honest placeholder. */
    public boolean draw(GuiGraphics graphics, String name, double x, double y, double pixels,
            ChartOrbitCamera camera, float partialTick) {
        if (failed || pixels < 1 || !Double.isFinite(pixels)) return false;
        PoseStack pose = graphics.pose();
        boolean pushed = false;
        try {
            refresh();
            Object planet = bodies.get(name);
            if (planet == null) return false;
            double radius = (double) api.radius.invoke(planet);
            if (!(radius > 0) || !Double.isFinite(radius)) return false;
            Object date = api.date.invoke(null, partialTick);
            if (date == null) return false;
            graphics.flush();
            // Local depth per model; painter order handles astronomical separation.
            RenderSystem.clear(256, net.minecraft.client.Minecraft.ON_OSX);
            pose.pushPose();
            pushed = true;
            pose.translate(x, y, 100);
            pose.scale(1, -1, 1);
            pose.mulPose(new Quaternionf().rotateX((float) camera.pitch()).rotateY((float) camera.yaw()));
            RenderSystem.enableDepthTest();
            boolean missing = (boolean) api.render.invoke(null, planet, api.zero, pose, date,
                    radius / pixels, graphics.bufferSource(), 1f, 1f, 1f, 1f);
            graphics.flush();
            if (missing) request(planet);
            return !missing;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            unavailable(error);
            return false;
        } finally {
            if (pushed) pose.popPose();
            RenderSystem.disableDepthTest();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    private void request(Object planet) throws ReflectiveOperationException {
        int id = (int) api.id.invoke(planet);
        long now = System.nanoTime();
        Long last = requested.get(id);
        if (last != null && now - last < 10_000_000_000L) return;
        // Bound requests when large datapacks are browsed; retries are slow and per-body.
        if (now < nextRequest) return;
        nextRequest = now + 250_000_000L;
        requested.put(id, now);
        PacketDistributor.sendToServer((CustomPacketPayload) api.request.newInstance(
                new int[]{id}, (int) api.maximumScale.invoke(null)));
    }

    private void refresh() throws ReflectiveOperationException {
        if (failed) return;
        if (api == null) api = resolve();
        Object current = api.universe.invoke(null);
        if (current == universe) return;
        universe = current;
        bodies.clear();
        requested.clear();
        if (current == null) return;
        for (Object planet : (Collection<?>) api.planets.invoke(current)) {
            if (bodies.size() >= io.github.jammersmurph.morecosmonautics.navigation.ChartRules.MAX_PLANETS) break;
            String name = (String) api.name.invoke(api.frame.invoke(planet));
            bodies.put(name, planet);
        }
    }

    private void unavailable(Throwable error) {
        if (!failed) MoreCosmonautics.LOGGER.warn("3D chart planet models unavailable; navigation remains usable", error);
        failed = true;
    }

    private static Api resolve() throws ReflectiveOperationException {
        var loader = ChartPlanetRenderer.class.getClassLoader();
        Class<?> handler = Class.forName("dev.devce.rocketnautics.client.DeepSpaceHandler", false, loader);
        Class<?> planet = Class.forName("dev.devce.rocketnautics.content.orbit.universe.CubePlanet", false, loader);
        Class<?> vector = Class.forName("dev.devce.rocketnautics.shaded.hipparchus.geometry.euclidean.threed.Vector3D", false, loader);
        Method date = handler.getMethod("getPredictedUniverseDate", float.class);
        Method universe = handler.getMethod("getUniverse");
        Method frame = planet.getMethod("frame");
        Class<?> request = Class.forName("dev.devce.rocketnautics.network.PlanetRenderRequestPayload", false, loader);
        Class<?> sky = Class.forName("dev.devce.rocketnautics.client.SkyHandler", false, loader);
        Method rotation = planet.getMethod("getRotationAtTime", date.getReturnType());
        Class<?> helper = Class.forName("dev.devce.rocketnautics.api.orbit.DeepSpaceHelper", false, loader);
        Class<?> config = Class.forName("dev.devce.rocketnautics.RocketConfig", false, loader);
        Object server = config.getField("SERVER").get(null);
        return new Api(universe, universe.getReturnType().getMethod("getPlanets"), frame,
                frame.getReturnType().getMethod("getName"), planet.getMethod("radius"), planet.getMethod("id"),
                date, handler.getMethod("renderHoloPlanet", planet, vector, PoseStack.class, date.getReturnType(),
                        double.class, MultiBufferSource.class, float.class, float.class, float.class, float.class),
                vector.getField("ZERO").get(null), request.getConstructor(int[].class, int.class),
                sky.getMethod("getMaximumScale"), rotation, helper.getMethod("adapt", rotation.getReturnType()),
                server.getClass().getField("planetShape").get(server));
    }

    private record Api(Method universe, Method planets, Method frame, Method name, Method radius, Method id,
                       Method date, Method render, Object zero, Constructor<?> request, Method maximumScale,
                       Method rotation, Method adapt, Object shape) {}
}
