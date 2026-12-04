package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.foundation.ColorOrder;
import com.lycoris.loconautics.foundation.LoconauticsBlockProperties;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HeadlightBlocks {
    private HeadlightBlocks() {}

    public static final DyeColor TAB_COLOR = DyeColor.RED;

    public static final Map<HeadlightType, Map<DyeColor, DeferredHolder<Block, HeadlightBlock>>> BLOCKS =
            new EnumMap<>(HeadlightType.class);

    public static final Map<HeadlightType, Map<DyeColor, DeferredHolder<Item, HeadlightBlockItem>>> ITEMS =
            new EnumMap<>(HeadlightType.class);

    static {
        for (HeadlightType type : HeadlightType.values()) {
            Map<DyeColor, DeferredHolder<Block, HeadlightBlock>> blocks = new LinkedHashMap<>();
            Map<DyeColor, DeferredHolder<Item, HeadlightBlockItem>> items = new LinkedHashMap<>();
            for (DyeColor color : ColorOrder.ORDER) {
                DeferredHolder<Block, HeadlightBlock> block = LoconauticsRegistries.BLOCKS.register(
                        name(type, color), () -> new HeadlightBlock(
                                LoconauticsBlockProperties.metallic().noOcclusion(), type, color));
                blocks.put(color, block);
                items.put(color, LoconauticsRegistries.ITEMS.register(name(type, color), () ->
                        new HeadlightBlockItem(block.get(), new Item.Properties().stacksTo(64))));
            }
            BLOCKS.put(type, blocks);
            ITEMS.put(type, items);
        }
    }

    public static String name(HeadlightType type, DyeColor color) {
        return color.getSerializedName() + "_" + type.getSerializedName() + "_headlight";
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeadlightBlockEntity>>
            HEADLIGHT_BE = LoconauticsRegistries.BLOCK_ENTITIES.register("headlight", () ->
            BlockEntityType.Builder
                    .of(HeadlightBlocks::createBE, BLOCKS.values().stream()
                            .flatMap(map -> map.values().stream())
                            .map(DeferredHolder::get).toArray(Block[]::new))
                    .build(null));

    static HeadlightBlockEntity createBE(BlockPos pos, BlockState state) {
        return new HeadlightBlockEntity(HEADLIGHT_BE.get(), pos, state);
    }

    public static void init() {}
}
