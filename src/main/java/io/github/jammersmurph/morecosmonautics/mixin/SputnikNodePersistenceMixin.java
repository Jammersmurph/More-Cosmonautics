package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.compat.PendingNodeControls;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "dev.devce.websnodelib.api.WNode", remap = false)
public abstract class SputnikNodePersistenceMixin {
    @Shadow public abstract List<?> getElements();
    @Shadow public abstract HolderLookup.Provider getRegistryAccess();
    @Unique private final PendingNodeControls morecosmonautics$controls = new PendingNodeControls();
    @Unique private static MethodHandle morecosmonautics$elementLoad;

    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("HEAD"))
    private void morecosmonautics$resetControls(CompoundTag tag, CallbackInfo ci) {
        morecosmonautics$controls.clear();
    }

    @Inject(method = "load(Lnet/minecraft/nbt/CompoundTag;)V", at = @At("RETURN"))
    private void morecosmonautics$deferMissingControls(CompoundTag tag, CallbackInfo ci) {
        morecosmonautics$controls.remember(tag, getElements().size());
    }

    @Inject(method = "addElement(Ldev/devce/websnodelib/api/WElement;)V", at = @At("RETURN"))
    private void morecosmonautics$restoreCreatedControl(@Coerce Object element, CallbackInfo ci) {
        morecosmonautics$restoreControls();
    }

    @Inject(method = "evaluate()V", at = @At("HEAD"))
    private void morecosmonautics$restoreBeforeEvaluation(CallbackInfo ci) {
        morecosmonautics$restoreControls();
    }

    @Inject(method = "save()Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"))
    private void morecosmonautics$keepUncreatedControls(CallbackInfoReturnable<CompoundTag> cir) {
        morecosmonautics$controls.preserve(cir.getReturnValue());
    }

    @Unique
    private void morecosmonautics$restoreControls() {
        List<?> elements = getElements();
        morecosmonautics$controls.restore(elements.size(), getRegistryAccess() != null, (index, saved) -> {
            try {
                if (morecosmonautics$elementLoad == null) {
                    Class<?> element = Class.forName("dev.devce.websnodelib.api.WElement", false,
                            getClass().getClassLoader());
                    // Exact descriptor: do not enumerate this UI class's client-only methods on a server.
                    morecosmonautics$elementLoad = MethodHandles.publicLookup().findVirtual(element, "load",
                            MethodType.methodType(void.class, CompoundTag.class));
                }
                morecosmonautics$elementLoad.invoke(elements.get(index), saved);
            } catch (Throwable error) {
                if (error instanceof VirtualMachineError fatal) throw fatal;
                throw new IllegalStateException("Could not restore deferred Sputnik control; NBT retained", error);
            }
        });
    }
}
