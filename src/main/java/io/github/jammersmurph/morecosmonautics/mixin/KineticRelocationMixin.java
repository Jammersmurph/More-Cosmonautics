package io.github.jammersmurph.morecosmonautics.mixin;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import io.github.jammersmurph.morecosmonautics.compat.KineticPlotRecovery;
import io.github.jammersmurph.morecosmonautics.warp.KineticRelocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.KineticBlockEntity", remap = false)
public abstract class KineticRelocationMixin {
    @Shadow public BlockPos source;
    @Shadow public Long network;
    @Shadow public boolean updateSpeed;
    @Shadow public abstract void clearKineticInformation();
    @Unique private boolean morecosmonautics$relocated;
    @Unique private boolean morecosmonautics$checked;

    @ModifyVariable(method = "read", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private CompoundTag morecosmonautics$discardTransferredConnections(CompoundTag tag,
            CompoundTag original, HolderLookup.Provider registries, boolean clientPacket) {
        if (!clientPacket && tag.getBoolean(KineticRelocation.MOVED)) {
            morecosmonautics$relocated = true;
            morecosmonautics$checked = false;
            return KineticRelocation.withoutConnections(tag);
        }
        return tag;
    }

    // tick runs attachKinetics BEFORE SmartBlockEntity calls initialize; cover both
    // entry points so stale networks are never joined by this entity first.
    @Inject(method = {"initialize", "tick"}, at = @At("HEAD"))
    private void morecosmonautics$rebuildBeforeJoiningNetwork(CallbackInfo ci) {
        BlockEntity entity = (BlockEntity) (Object) this;
        if (morecosmonautics$checked || entity.getLevel() == null || entity.getLevel().isClientSide()) {
            return;
        }
        morecosmonautics$checked = true;
        boolean recovery = KineticPlotRecovery.needsRecovery(entity, source, network);
        if (morecosmonautics$relocated || recovery) {
            // Not attached to a network yet: don't call removeSource/setNetwork,
            // which would notify the abandoned network we are trying to avoid.
            clearKineticInformation();
            updateSpeed = true;
            KineticPlotRecovery.reactivateGenerator(entity);
            MoreCosmonautics.LOGGER.info("{} kinetic connections at {} in {}",
                    recovery ? "Recovering abandoned" : "Rebuilding relocated",
                    entity.getBlockPos(), entity.getLevel().dimension().location());
            morecosmonautics$relocated = false;
        }
    }
}
