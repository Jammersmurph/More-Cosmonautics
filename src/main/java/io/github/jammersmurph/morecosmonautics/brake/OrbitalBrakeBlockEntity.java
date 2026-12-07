package io.github.jammersmurph.morecosmonautics.brake;

import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.tuple.Pair;

/** Create owns frequency editing, persistence, network registration and receiver signal loss. */
public final class OrbitalBrakeBlockEntity extends SmartBlockEntity {
    private int wirelessPower;
    private String status = "Waiting for server update";

    public OrbitalBrakeBlockEntity(BlockPos pos, BlockState state) {
        super(BrakeBlocks.ORBITAL_BRAKE_ENTITY.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(LinkBehaviour.receiver(this, Pair.of(new FrequencySlot(0.3125), new FrequencySlot(0.6875)),
                strength -> wirelessPower = BrakeRules.signal(0, strength)));
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level != null && !level.isClientSide) OrbitalBrakeController.track(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && !level.isClientSide) OrbitalBrakeController.track(this);
    }

    public int inputPower() {
        return level == null || level.isClientSide ? 0
                : BrakeRules.signal(level.getBestNeighborSignal(worldPosition), wirelessPower);
    }

    public boolean currentIn(Level world) {
        return !isRemoved() && level == world && world.isLoaded(worldPosition)
                && world.getBlockEntity(worldPosition) == this;
    }

    public void status(String value) { status = value; }
    public Component statusMessage() {
        return Component.translatable("message.morecosmonautics.orbital_brake",
                inputPower(), status);
    }

    @Override
    public void invalidate() {
        if (level != null && !level.isClientSide) OrbitalBrakeController.untrack(this);
        super.invalidate();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide) OrbitalBrakeController.untrack(this);
        wirelessPower = 0;
        super.onChunkUnloaded();
    }

    private static final class FrequencySlot extends ValueBoxTransform.Sided {
        private final double x;
        private FrequencySlot(double x) { this.x = x; }
        @Override protected Vec3 getSouthLocation() { return new Vec3(x, 0.5, 1.005); }
        @Override protected boolean isSideActive(BlockState state, Direction side) { return side == Direction.UP; }
    }
}
