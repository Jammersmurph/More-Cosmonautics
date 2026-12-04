package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.JetpackGate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.content.items.JetpackItem", remap = false)
public abstract class JetpackDisableMixin {
    @Inject(method = "isActive(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$inactive(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (JetpackGate.disabled()) cir.setReturnValue(false);
    }

    @Inject(method = "getWornItem", at = @At("HEAD"), cancellable = true)
    private static void morecosmonautics$notWorn(Entity entity, CallbackInfoReturnable<ItemStack> cir) {
        if (JetpackGate.disabled()) cir.setReturnValue(ItemStack.EMPTY);
    }

    @Inject(method = "toggle", at = @At("HEAD"), cancellable = true)
    private static void morecosmonautics$disabledMessage(ServerPlayer player, CallbackInfo ci) {
        if (JetpackGate.disabled()) {
            player.displayClientMessage(Component.translatable("message.morecosmonautics.jetpack_disabled"), true);
            ci.cancel();
        }
    }

    @Inject(method = "getAir", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$noAir(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (JetpackGate.disabled()) cir.setReturnValue(0);
    }

    @Inject(method = "setAir", at = @At("HEAD"), cancellable = true)
    private void morecosmonautics$preserveFuel(ItemStack stack, int air, CallbackInfoReturnable<Integer> cir) {
        if (JetpackGate.disabled()) cir.setReturnValue(0);
    }

    // Override the inherited NeoForge armor-slot eligibility, without unregistering the item.
    public boolean canEquip(ItemStack stack, EquipmentSlot slot, LivingEntity wearer) {
        return !JetpackGate.disabled() && wearer.getEquipmentSlotForItem(stack) == slot;
    }
}
