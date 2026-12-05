package io.github.jammersmurph.morecosmonautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.movement.TransitionRiders;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "dev.egg.SubLevelWarper", remap = false)
public abstract class TransitionVehicleDiscoveryMixin {
    // Capture the actual first-loop ship without resolving optional native types in a local-variable handler.
    @WrapOperation(method = "WarpSubLevels", at = @At(value = "INVOKE", ordinal = 0,
            target = "Ljava/util/Collection;iterator()Ljava/util/Iterator;"))
    private static Iterator<?> morecosmonautics$captureTransferShip(Collection<?> ships, Operation<Iterator<?>> original) {
        return TransitionRiders.captureShips(original.call(ships));
    }

    @WrapOperation(method = "WarpSubLevels", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private static List<Entity> morecosmonautics$includeCapturedSeats(ServerLevel source, Entity except, AABB bounds,
            Operation<List<Entity>> original) {
        try {
            return TransitionRiders.candidates(original.call(source, except, bounds), source);
        } finally { TransitionRiders.clearCurrentShip(); }
    }
}
