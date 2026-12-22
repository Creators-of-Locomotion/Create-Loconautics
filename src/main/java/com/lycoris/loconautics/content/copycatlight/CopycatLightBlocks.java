package com.lycoris.loconautics.content.copycatlight;

import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class CopycatLightBlocks {
    private CopycatLightBlocks() {}

    public static final DeferredHolder<Block, CopycatLightBlock> BLOCK =
            LoconauticsRegistries.BLOCKS.register("copycat_light", () -> new CopycatLightBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.5f)
                            .sound(SoundType.NETHERITE_BLOCK)
                            .noOcclusion()));

    public static final DeferredHolder<Item, CopycatLightItem> ITEM =
            LoconauticsRegistries.ITEMS.register("copycat_light", () ->
                    new CopycatLightItem(BLOCK.get(), new Item.Properties().stacksTo(64)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopycatLightBlockEntity>> BE =
            LoconauticsRegistries.BLOCK_ENTITIES.register("copycat_light", () ->
                    BlockEntityType.Builder.of(CopycatLightBlocks::createBE, BLOCK.get()).build(null));

    private static CopycatLightBlockEntity createBE(BlockPos pos, BlockState state) {
        return new CopycatLightBlockEntity(BE.get(), pos, state);
    }

    public static void init() {}
}
