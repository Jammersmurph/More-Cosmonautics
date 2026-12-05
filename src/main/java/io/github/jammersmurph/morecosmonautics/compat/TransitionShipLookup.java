package io.github.jammersmurph.morecosmonautics.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.core.Vec3i;

/** Exact public API descriptors avoid inspecting Sable's client-only overloads on a server. */
public final class TransitionShipLookup {
    private static Api api;
    private TransitionShipLookup() {}

    public static UUID host(Entity entity) throws ReflectiveOperationException {
        try {
            resolve();
            Object ship = api.containing.invoke(api.helper.get(null), entity.level(), entity.blockPosition());
            return ship == null ? null : (UUID) api.id.invoke(ship);
        } catch (ReflectiveOperationException error) {
            throw error;
        } catch (Throwable error) {
            if (error instanceof VirtualMachineError fatal) throw fatal;
            if (error instanceof ThreadDeath fatal) throw fatal;
            throw new ReflectiveOperationException("Cannot identify transition vehicle's ship", error);
        }
    }

    public static UUID id(Object ship) throws ReflectiveOperationException {
        try {
            resolve();
            return (UUID) api.id.invoke(ship);
        } catch (ReflectiveOperationException error) {
            throw error;
        } catch (Throwable error) {
            if (error instanceof VirtualMachineError fatal) throw fatal;
            if (error instanceof ThreadDeath fatal) throw fatal;
            throw new ReflectiveOperationException("Cannot identify transferring ship", error);
        }
    }

    private static void resolve() throws ReflectiveOperationException {
        if (api != null) return;
        var lookup = MethodHandles.publicLookup();
        Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable", false, TransitionShipLookup.class.getClassLoader());
        var helper = sable.getField("HELPER");
        Class<?> ship = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel", false, sable.getClassLoader());
        api = new Api(helper,
                lookup.findVirtual(helper.getType(), "getContaining", MethodType.methodType(ship, Level.class, Vec3i.class)),
                lookup.findVirtual(ship, "getUniqueId", MethodType.methodType(UUID.class)));
    }

    private record Api(Field helper, MethodHandle containing, MethodHandle id) {}
}
