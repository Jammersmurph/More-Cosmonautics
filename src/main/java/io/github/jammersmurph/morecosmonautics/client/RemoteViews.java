package io.github.jammersmurph.morecosmonautics.client;

import io.github.jammersmurph.morecosmonautics.movement.OrientationMath;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

/** Client-world-scoped, weakly owned samples for remote swimming body rendering only. */
public final class RemoteViews {
    private static final Map<Player, Sample> SAMPLES = new WeakHashMap<>();

    private RemoteViews() {}

    public static void receive(int id, Quaternionf frame) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !OrientationMath.valid(frame)) {
            return;
        }
        if (minecraft.level.getEntity(id) instanceof Player player && player != minecraft.player) {
            SAMPLES.computeIfAbsent(player, ignored -> new Sample(frame)).target.set(frame).normalize();
        }
    }

    public static void tick() {
        var level = Minecraft.getInstance().level;
        SAMPLES.entrySet().removeIf(entry -> entry.getKey().level() != level || entry.getKey().isRemoved());
        for (Sample sample : SAMPLES.values()) {
            sample.previous.set(sample.current);
            sample.current.slerp(sample.target, 0.4f);
        }
    }

    public static Quaternionf frame(Player player, float partialTick) {
        Sample sample = SAMPLES.get(player);
        return sample == null
                ? OrientationMath.vanilla(player.getViewYRot(partialTick), player.getViewXRot(partialTick))
                : new Quaternionf(sample.previous).slerp(sample.current, partialTick);
    }

    public static void clear() {
        SAMPLES.clear();
    }

    private static final class Sample {
        final Quaternionf target;
        final Quaternionf current;
        final Quaternionf previous;

        Sample(Quaternionf frame) {
            target = new Quaternionf(frame);
            current = new Quaternionf(frame);
            previous = new Quaternionf(frame);
        }
    }
}
