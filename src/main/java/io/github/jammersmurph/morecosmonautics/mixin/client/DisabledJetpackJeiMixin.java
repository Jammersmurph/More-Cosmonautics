package io.github.jammersmurph.morecosmonautics.mixin.client;

import io.github.jammersmurph.morecosmonautics.compat.JetpackGate;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional JEI 19 adapter. No JEI classes/dependency on the common or CI loading path. */
@Pseudo
@Mixin(targets = "mezz.jei.library.plugins.vanilla.ingredients.ItemStackListFactory", remap = false)
public abstract class DisabledJetpackJeiMixin {
    @Inject(method = "create", at = @At("RETURN"), cancellable = true, require = 0)
    private static void morecosmonautics$hideJetpack(CallbackInfoReturnable<List<ItemStack>> cir) {
        if (!JetpackGate.disabled()) return;
        var visible = new ArrayList<>(cir.getReturnValue());
        visible.removeIf(JetpackGate::isJetpack);
        cir.setReturnValue(visible);
    }
}
