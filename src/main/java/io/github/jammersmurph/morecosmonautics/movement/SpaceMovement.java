package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.compat.DeepAirGravity;
import io.github.jammersmurph.morecosmonautics.compat.TravelTimeBridge;
import io.github.jammersmurph.morecosmonautics.navigation.NavigationSettings;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class SpaceMovement {
    private SpaceMovement() {}

    public static boolean isDeepSpace(Level level) {
        return SpaceRules.isDeepSpace(level.dimension().location().toString());
    }

    public static boolean hasArtificialGravity(Player player) {
        return isDeepSpace(player.level())
                && ((GravityState) player).morecosmonautics$hasArtificialGravity();
    }

    public static boolean isFloating(LivingEntity entity) {
        return entity instanceof Player player
                && isDeepSpace(player.level())
                && !hasArtificialGravity(player)
                && player.isAlive()
                && !player.isSpectator()
                && !player.getAbilities().flying
                && !player.isPassenger()
                && !player.isSleeping()
                && !player.isFallFlying()
                && !player.isInWater()
                && !player.isInLava()
                && !player.isInFluidType()
                && !player.onClimbable()
                && !player.hasEffect(MobEffects.LEVITATION);
    }

    public static void onPlayerTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide()) {
            boolean active = isDeepSpace(player.level()) && DeepAirGravity.hasGravity(player);
            ((GravityState) player).morecosmonautics$setArtificialGravity(active);
        }
    }

    public static void resolveCollision(LivingEntity entity, Vec3 incoming) {
        DriftPhysics.Motion result = DriftPhysics.collide(motion(incoming), motion(entity.getDeltaMovement()),
                entity.horizontalCollision || entity.verticalCollision);
        entity.setDeltaMovement(vector(result));
        // Let the existing travel/pressure code continue, but don't apply floor
        // friction to a rebound that has already left the floor.
        if (result.y() > 0) {
            entity.setOnGround(false);
        }
        entity.resetFallDistance();
    }

    private static DriftPhysics.Motion motion(Vec3 vector) {
        return new DriftPhysics.Motion(vector.x, vector.y, vector.z);
    }

    private static Vec3 vector(DriftPhysics.Motion motion) {
        return new Vec3(motion.x(), motion.y(), motion.z());
    }

    public static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("morecosmonautics")
                .then(Commands.literal("gravitydebug").executes(context -> {
                    Player player = context.getSource().getPlayerOrException();
                    for (String line : DeepAirGravity.diagnose(player)) {
                        context.getSource().sendSuccess(() -> Component.literal(line), false);
                    }
                    return 1;
                }))
                .then(Commands.literal("status").executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    String status = "Dimension: " + player.level().dimension().location()
                            + " | Deep Air: " + DeepAirGravity.availability()
                            + " | Artificial gravity: " + hasArtificialGravity(player)
                            + " | Floating: " + isFloating(player)
                            + " | Effective gravity: " + player.getGravity();
                    context.getSource().sendSuccess(() -> Component.literal(status), false);
                    context.getSource().sendSuccess(() -> Component.literal(TravelTimeBridge.diagnose(player)), false);
                    context.getSource().sendSuccess(() -> Component.literal(
                            "Configured deep-space ship engine thrust: "
                            + NavigationSettings.SPACE_SHIP_THRUST_MULTIPLIER.get()
                            + "x (RCS, players and other dimensions: native; fuel unchanged)"), false);
                    return 1;
                })));
    }
}
