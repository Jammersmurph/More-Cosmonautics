package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Explicit, bounded client-side measurements only. Never changes physics or queries Deep Air. */
public final class GravityTrace {
    private static UUID owner;
    private static long deadline;

    private GravityTrace() {}

    public static void start(Player player) {
        if (!player.level().isClientSide()) return;
        owner = player.getUUID();
        deadline = player.level().getGameTime() + 80;
        record(player, "START", "80-tick read-only gravity trace");
    }

    public static void clear() {
        owner = null;
    }

    public static boolean active(LivingEntity entity) {
        return owner != null && entity.level().isClientSide() && owner.equals(entity.getUUID());
    }

    public static void tick(Player player) {
        if (active(player) && player.level().getGameTime() >= deadline) {
            record(player, "END", "trace complete");
            clear();
        }
    }

    public static void record(LivingEntity entity, String stage, Object detail) {
        if (!active(entity)) return;
        MoreCosmonautics.LOGGER.info(
                "Compartment gravity trace tick={} stage={} position={} velocity={} grounded={} detail={}",
                entity.level().getGameTime(), stage, entity.position(), entity.getDeltaMovement(),
                entity.onGround(), detail);
    }

    public static void travelStart(LivingEntity entity, Vec3 input) {
        if (!(entity instanceof Player player) || !active(entity)) return;
        var below = player.getBlockPosBelowThatAffectsMyMovement();
        record(entity, "travel-start", "input=" + input
                + " active=" + SpaceMovement.hasArtificialGravity(player)
                + " mode=" + ((GravityState) player).morecosmonautics$shipGravityEnabled()
                + " posePending=" + ((GravityState) player).morecosmonautics$gravityPosePending()
                + " eligible=" + SpaceMovement.usesShipGravity(player)
                + " down=" + CompartmentFrame.down(((GravityState) player).morecosmonautics$gravityFrame())
                + " scalar=" + player.getGravity()
                + " localControl=" + player.isControlledByLocalInstance()
                + " discardFriction=" + player.shouldDiscardFriction()
                + " worldChunk=" + player.level().hasChunkAt(player.blockPosition())
                + " belowChunk=" + player.level().hasChunkAt(below)
                + " below=" + below
                + " passenger=" + player.isPassenger()
                + " climbable=" + player.onClimbable()
                + " fluid=" + player.isInFluidType());
    }
}
