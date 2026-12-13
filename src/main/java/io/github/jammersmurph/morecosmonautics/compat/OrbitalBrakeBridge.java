package io.github.jammersmurph.morecosmonautics.compat;

import io.github.jammersmurph.morecosmonautics.brake.BrakeOrbitFactory;
import io.github.jammersmurph.morecosmonautics.brake.BrakeRules;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** Only the powered brake block writes travel. No engine, course, clock, body-range or exclusivity policy. */
public final class OrbitalBrakeBridge {
    private static Api api;
    private OrbitalBrakeBridge() {}

    public static List<Object> loaded(Object instance, MinecraftServer server) throws ReflectiveOperationException {
        resolve();
        var loaded = new ArrayList<Object>();
        api.collect.invoke(instance, server, (Consumer<Object>) loaded::add);
        return loaded;
    }

    public static void brakeOrbit(Object instance, Object position, int signal) throws ReflectiveOperationException {
        BrakeOrbitFactory.release(position);
        double retained = BrakeRules.retention(signal, BrakeRules.TICK_SECONDS);
        if (retained >= 1) return;
        resolve();
        Object oldCoords = api.currentPv.invoke(position), frame = api.frame.invoke(position);
        Object universe = api.universe.invoke(api.manager.invoke(instance));
        Vector3d before = vector(api.pvVelocity.invoke(oldCoords));
        double keep = BrakeRules.settledRetention(retained, before.length());
        Vector3d after = keep == 0 ? new Vector3d() : before.mul(keep);
        Object newCoords = api.coordinates.newInstance(api.time.invoke(position), api.pvPosition.invoke(oldCoords),
                api.vector.newInstance(after.x, after.y, after.z));
        try {
            BrakeOrbitFactory.holding(signal >= 15);
            api.init.invoke(position, universe, frame, newCoords);
        } finally {
            BrakeOrbitFactory.holding(false);
        }
        api.dirty.invoke(api.manager.invoke(instance));
        api.sync.invoke(instance);
    }

    public static void brakeLocalBlock(Object ship, int signal) throws ReflectiveOperationException {
        double retained = BrakeRules.retention(signal, BrakeRules.TICK_SECONDS);
        if (retained >= 1) return;
        resolve();
        if ((boolean) api.removed.invoke(ship)) return;
        Object handle = api.handle.invoke(null, ship);
        if (handle == null || !(boolean) api.valid.invoke(handle)) return;
        Vector3d before = new Vector3d((Vector3dc) api.localVelocity.invoke(handle, new Vector3d()));
        double keep = BrakeRules.settledRetention(retained, before.length());
        api.addVelocity.invoke(handle, new Vector3d(before).mul(keep - 1), new Vector3d());
    }

    private static Vector3d vector(Object value) throws ReflectiveOperationException {
        return new Vector3d((double) api.x.invoke(value), (double) api.y.invoke(value), (double) api.z.invoke(value));
    }

    private static void resolve() throws ReflectiveOperationException {
        if (api != null) return;
        ClassLoader loader = OrbitalBrakeBridge.class.getClassLoader();
        Class<?> ship = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel", false, loader);
        Class<?> instance = Class.forName("dev.devce.rocketnautics.content.orbit.DeepSpaceInstance", false, loader);
        Method position = instance.getMethod("getPosition"), manager = instance.getMethod("getManager");
        Class<?> pos = position.getReturnType();
        Method time = pos.getMethod("getLocalUniverseTime"), frame = pos.getMethod("getFrame");
        Class<?> coordinates = pos.getMethod("getCurrentPVCoords").getReturnType();
        Method pvPosition = coordinates.getMethod("getPosition"), pvVelocity = coordinates.getMethod("getVelocity");
        Class<?> vector = pvPosition.getReturnType();
        Method universe = manager.getReturnType().getMethod("getUniverse");
        Class<?> handle = Class.forName("dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle", false, loader);
        api = new Api(instance.getMethod("collectLoadedSublevels", MinecraftServer.class, Consumer.class),
                ship.getMethod("isRemoved"), time, frame, pos.getMethod("getCurrentPVCoords"), pvPosition, pvVelocity,
                coordinates.getConstructor(time.getReturnType(), vector, vector),
                vector.getConstructor(double.class, double.class, double.class),
                vector.getMethod("getX"), vector.getMethod("getY"), vector.getMethod("getZ"),
                pos.getMethod("init", universe.getReturnType(), frame.getReturnType(), coordinates),
                handle.getMethod("of", ship), handle.getMethod("isValid"),
                handle.getMethod("getLinearVelocity", Vector3d.class),
                handle.getMethod("addLinearAndAngularVelocity", Vector3dc.class, Vector3dc.class),
                instance.getMethod("forceClientSync"), manager, universe, manager.getReturnType().getMethod("setDirty"));
    }

    private record Api(Method collect, Method removed, Method time, Method frame, Method currentPv,
                       Method pvPosition, Method pvVelocity, Constructor<?> coordinates, Constructor<?> vector,
                       Method x, Method y, Method z, Method init, Method handle, Method valid,
                       Method localVelocity, Method addVelocity, Method sync, Method manager, Method universe, Method dirty) {}
}
