package io.github.jammersmurph.morecosmonautics.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.jammersmurph.morecosmonautics.client.HelmetNavigationHud;
import io.github.jammersmurph.morecosmonautics.client.ClientSettings;
import io.github.jammersmurph.morecosmonautics.movement.SpaceMovement;
import io.github.jammersmurph.morecosmonautics.navigation.HelmetHudRules;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@Pseudo
@Mixin(targets = "dev.devce.rocketnautics.client.HelmetHudHandler", remap = false)
public abstract class HelmetNavigationHudMixin {
    @Shadow public static boolean hudEnabled;
    @Shadow public static boolean isHelmetWornInDeepSpace() { throw new AssertionError(); }

    @WrapOperation(method = "onClientTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z"))
    private static boolean morecosmonautics$rememberHudChoice(KeyMapping key, Operation<Boolean> original) {
        boolean pressed = original.call(key);
        var mc = Minecraft.getInstance();
        if (pressed && mc.player != null && mc.level != null && SpaceMovement.isDeepSpace(mc.level)) {
            // Native code flips hudEnabled immediately after this consumed keypress.
            var preference = ClientSettings.HELMET_HUD_EXPLICITLY_DISABLED;
            preference.set(hudEnabled);
            preference.save();
        }
        return pressed;
    }

    @Inject(method = "onClientTick", at = @At("TAIL"))
    private static void morecosmonautics$autoEnableTracking(ClientTickEvent.Post event, CallbackInfo ci) {
        hudEnabled = HelmetHudRules.enabled(hudEnabled, ClientSettings.HELMET_HUD_EXPLICITLY_DISABLED.get(),
                HelmetNavigationHud.target().isPresent(), isHelmetWornInDeepSpace());
    }

    @Inject(method = "onRenderLevelStage", at = @At("HEAD"), cancellable = true)
    private static void morecosmonautics$labeledVelocityGuide(RenderLevelStageEvent event, CallbackInfo ci) {
        if (HelmetNavigationHud.replacesVelocityGuide()) ci.cancel();
    }

    // The fourth line is ECC. Appending here inherits the native helmet-only and HUD-toggle gates.
    @WrapOperation(method = "onRenderGuiLayerPre", at = @At(value = "INVOKE", ordinal = 3,
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"))
    private static int morecosmonautics$personalTrip(GuiGraphics graphics, Font font, Component text,
            int x, int y, int color, boolean shadow, Operation<Integer> original) {
        int result = original.call(graphics, font, text, x, y, color, shadow);
        HelmetNavigationHud.render(graphics, font, x, y + 12, color);
        return result;
    }
}
