package com.lycoris.loconautics.content.smokestack;

import com.lycoris.loconautics.foundation.ColorOrder;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SmokestackTypes {
    public static final List<String> NAMES = List.of(
            "diamond", "balloon", "bellmouth", "kobel", "giesl", "raincap", "crown");
    public static final Map<String, DeferredHolder<Block, TrimmedSmokestackBlock>> BLOCKS = new LinkedHashMap<>();
    public static final Map<String, DeferredHolder<Block, SmokestackSegmentBlock>> SEGMENTS = new LinkedHashMap<>();
    public static final Map<String, DeferredHolder<Item, BlockItem>> ITEMS = new LinkedHashMap<>();
    public static final Map<String, DeferredHolder<Item, BlockItem>> DYED_ITEMS = new LinkedHashMap<>();

    private static final List<Integer> SEGMENT_WIDTHS = List.of(6, 8, 8, 6, 4, 4, 8);
    private static final String FLAT_TYPE = "giesl";
    private static final int FLAT_DEPTH = 12;

    static {
        for (String name : NAMES) {
            register(name, name + "_smokestack");
        }
        for (String name : NAMES) {
            for (DyeColor color : ColorOrder.ORDER) {
                String id = dyedName(color, name);
                register(name, id);
                DYED_ITEMS.put(id, ITEMS.get(id));
            }
        }
    }

    private static void register(String name, String id) {
        DeferredHolder<Block, TrimmedSmokestackBlock> block = LoconauticsRegistries.BLOCKS.register(id,
                () -> new TrimmedSmokestackBlock(stackProperties()));
        BLOCKS.put(id, block);
        int width = SEGMENT_WIDTHS.get(NAMES.indexOf(name));
        boolean flat = name.equals(FLAT_TYPE);
        SEGMENTS.put(id, LoconauticsRegistries.BLOCKS.register(id + "_segment",
                () -> new SmokestackSegmentBlock(stackProperties(), block, width, flat ? FLAT_DEPTH : width, flat)));
        ITEMS.put(id, LoconauticsRegistries.ITEMS.register(id,
                () -> new BlockItem(block.get(), new Item.Properties().stacksTo(64))));
    }

    public static String dyedName(DyeColor color, String type) {
        return color.getSerializedName() + "_" + type + "_smokestack";
    }

    private SmokestackTypes() {
    }

    private static BlockBehaviour.Properties stackProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .strength(3.5f)
                .sound(SoundType.NETHERITE_BLOCK)
                .noOcclusion()
                .requiresCorrectToolForDrops();
    }

    public static Block[] allBlocks() {
        List<Block> all = new ArrayList<>();
        all.add(LoconauticsRegistries.SMOKESTACK.get());
        BLOCKS.values().forEach(block -> all.add(block.get()));
        return all.toArray(new Block[0]);
    }

    public static void init() {
    }
}
