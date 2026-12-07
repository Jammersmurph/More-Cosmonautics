package io.github.jammersmurph.morecosmonautics.brake;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class OrbitalBrakeBlock extends Block implements IBE<OrbitalBrakeBlockEntity> {
    public static final MapCodec<OrbitalBrakeBlock> CODEC = simpleCodec(OrbitalBrakeBlock::new);

    public OrbitalBrakeBlock(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }
    @Override public Class<OrbitalBrakeBlockEntity> getBlockEntityClass() { return OrbitalBrakeBlockEntity.class; }
    @Override public BlockEntityType<? extends OrbitalBrakeBlockEntity> getBlockEntityType() {
        return BrakeBlocks.ORBITAL_BRAKE_ENTITY.get();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof OrbitalBrakeBlockEntity brake) {
            player.displayClientMessage(brake.statusMessage(), false);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        IBE.onRemove(state, level, pos, next);
        super.onRemove(state, level, pos, next, moving);
    }
}
