package io.github.jammersmurph.morecosmonautics.brake;

import io.github.jammersmurph.morecosmonautics.MoreCosmonautics;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class BrakeBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MoreCosmonautics.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MoreCosmonautics.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MoreCosmonautics.MOD_ID);

    public static final DeferredBlock<OrbitalBrakeBlock> ORBITAL_BRAKE = BLOCKS.register("orbital_brake",
            () -> new OrbitalBrakeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.5F).requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> ORBITAL_BRAKE_ITEM =
            ITEMS.registerSimpleBlockItem(ORBITAL_BRAKE, new Item.Properties());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OrbitalBrakeBlockEntity>> ORBITAL_BRAKE_ENTITY =
            ENTITIES.register("orbital_brake", () -> BlockEntityType.Builder.of(
                    OrbitalBrakeBlockEntity::new, ORBITAL_BRAKE.get()).build(null));

    private BrakeBlocks() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(BrakeBlocks::creative);
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.REDSTONE_BLOCKS)) event.accept(ORBITAL_BRAKE_ITEM);
    }
}
