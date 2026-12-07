package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.ShipGravityCollision;
import io.github.jammersmurph.morecosmonautics.movement.FloorContact;
import io.github.jammersmurph.morecosmonautics.movement.FloorContactState;
import io.github.jammersmurph.morecosmonautics.movement.GravityTrace;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Finish a confirmed ship-floor collision in the same frame as its gravity. */
@Mixin(value = Entity.class, priority = 900)
public abstract class CompartmentFloorContactMixin implements FloorContactState {
    @Unique private FloorContact morecosmonautics$contact;

    @Override
    public FloorContact morecosmonautics$floorContact() {
        if (morecosmonautics$contact == null) morecosmonautics$contact = new FloorContact();
        return morecosmonautics$contact;
    }

    @Inject(method = "move", at = @At("HEAD"))
    private void morecosmonautics$beginContact(MoverType type, Vec3 movement, CallbackInfo ci) {
        if (morecosmonautics$contact != null) morecosmonautics$contact.beginMove();
    }

    @Inject(method = "move", at = @At("RETURN"))
    private void morecosmonautics$finishContact(MoverType type, Vec3 movement, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (morecosmonautics$contact == null || !(entity instanceof Player player)
                || !player.level().isClientSide() || !player.isControlledByLocalInstance()
                || !ShipGravityCollision.owns(player)) return;
        Vec3 velocity = player.getDeltaMovement();
        Vector3d incoming = new Vector3d(velocity.x, velocity.y, velocity.z);
        if (!morecosmonautics$contact.supports(incoming)) return;
        Vector3d resolved = morecosmonautics$contact.resolve(incoming);
        GravityTrace.record(player, "floor-contact-before", morecosmonautics$contact.normal());
        player.setDeltaMovement(resolved.x, resolved.y, resolved.z);
        player.verticalCollision = true;
        player.verticalCollisionBelow = true;
        player.setOnGround(true);
        GravityTrace.record(player, "floor-contact-after", resolved);
    }
}
