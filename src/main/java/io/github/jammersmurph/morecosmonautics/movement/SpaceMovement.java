package io.github.jammersmurph.morecosmonautics.movement;

import io.github.jammersmurph.morecosmonautics.compat.DeepAirGravity;
import io.github.jammersmurph.morecosmonautics.compat.NativeTravelReadout;
import io.github.jammersmurph.morecosmonautics.GameplaySettings;
import io.github.jammersmurph.morecosmonautics.compat.PlayerTiltGravity;
import com.mojang.brigadier.arguments.BoolArgumentType;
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
            // A seated/ragdoll player's hidden position must never sample compartment caches.
            var sample = isDeepSpace(player.level()) && player.isAlive() && !player.isPassenger()
                    ? DeepAirGravity.playerFrame(player) : null;
            var frame = sample == null ? null : sample.orientation();
            GravityState state = (GravityState) player;
            state.morecosmonautics$setGravityShip(sample == null ? null : sample.ship());
            state.morecosmonautics$setGravityFrame(frame);
            state.morecosmonautics$setShipGravityEnabled(frame != null
                    && GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.get()
                    && net.neoforged.fml.ModList.get().isLoaded("aero_player_tilt") && PlayerTiltGravity.available());
        }
    }

    /** Yield native seats, fluids, flight, ladders and equipment-related movement modes. */
    public static boolean usesShipGravity(Player player) {
        return usesShipFrame(player) && !player.onClimbable();
    }

    /** A ladder needs the ship frame for native tilted climbing, but never magnetic adhesion. */
    public static boolean usesShipFrame(Player player) {
        return hasArtificialGravity(player) && ((GravityState) player).morecosmonautics$shipGravityEnabled()
                && player.isAlive() && !player.isSpectator()
                && !player.isNoGravity() && !player.getAbilities().flying
                && !player.isPassenger() && !player.isSleeping() && !player.isFallFlying()
                && !player.isInWater() && !player.isInLava() && !player.isInFluidType()
                && !player.hasEffect(MobEffects.LEVITATION);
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
                .then(Commands.literal("brake").requires(source -> source.hasPermission(2)).executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    String result = io.github.jammersmurph.morecosmonautics.compat.ShipMotionBridge.requestBrake(player);
                    context.getSource().sendSuccess(() -> Component.literal(result), false);
                    return 1;
                }))
                .then(Commands.literal("flooranchor").requires(source -> source.hasPermission(2))
                        .executes(context -> {
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "anchorPlayerToSublevelFloor=" + GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.get()
                                    + " (live config; also requires active generator gravity and Player Tilt)"), false);
                            return 1;
                        })
                        .then(Commands.argument("enabled", BoolArgumentType.bool()).executes(context -> {
                            boolean enabled = BoolArgumentType.getBool(context, "enabled");
                            GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.set(enabled);
                            GameplaySettings.ANCHOR_PLAYER_TO_SUBLEVEL_FLOOR.save();
                            context.getSource().sendSuccess(() -> Component.literal(
                                    "anchorPlayerToSublevelFloor=" + enabled
                                    + "; applies on the next player tick. Powered generators still provide normal gravity when false."),
                                    true);
                            return 1;
                        })))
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
                            + " | Floor anchored: " + ((GravityState) player).morecosmonautics$shipGravityEnabled()
                            + " | Ship-local down: " + CompartmentFrame.down(
                                    ((GravityState) player).morecosmonautics$gravityFrame())
                            + " | Floating: " + isFloating(player)
                            + " | Effective gravity: " + player.getGravity();
                    context.getSource().sendSuccess(() -> Component.literal(status), false);
                    context.getSource().sendSuccess(() -> Component.literal(NativeTravelReadout.diagnose(player)), false);
                    return 1;
                })));
    }
}
