package com.lycoris.loconautics.content.block.grate;

import com.lycoris.loconautics.foundation.ColorOrder;
import com.lycoris.loconautics.foundation.LoconauticsBlockProperties;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Grates {
    public static final List<String> TYPES = List.of(
            "plain", "brace", "net", "mesh", "frame", "scaffold", "lattice", "grille");
    public static final String DEFAULT_TYPE = "plain";
    public static final String DEFAULT_COLOR = "industrial";

    public record Variant(DeferredHolder<Block, GrateBlock> block, DeferredHolder<Item, BlockItem> item) {
    }

    public static final Map<String, Map<String, Variant>> VARIANTS = registerVariants();

    private Grates() {}

    public static void init() {}

    public static Variant defaultVariant() {
        return VARIANTS.get(DEFAULT_TYPE).get(DEFAULT_COLOR);
    }

    private static Map<String, Map<String, Variant>> registerVariants() {
        Map<String, Map<String, Variant>> byType = new LinkedHashMap<>();
        for (String type : TYPES) {
            Map<String, Variant> byColor = new LinkedHashMap<>();
            for (DyeColor dye : ColorOrder.ORDER) {
                byColor.put(dye.getSerializedName(), register(type, dye.getSerializedName(), dye));
            }
            byColor.put(DEFAULT_COLOR, register(type, DEFAULT_COLOR, null));
            byType.put(type, Collections.unmodifiableMap(byColor));
        }
        return Collections.unmodifiableMap(byType);
    }

    private static Variant register(String type, String color, @Nullable DyeColor dye) {
        String id = color + "_" + type + "_grate";
        DeferredHolder<Block, GrateBlock> block = LoconauticsRegistries.BLOCKS.register(id, () ->
                new GrateBlock(properties(), type, dye));
        return new Variant(block, LoconauticsRegistries.ITEMS.register(id, () ->
                new BlockItem(block.get(), new Item.Properties())));
    }

    private static Properties properties() {
        return LoconauticsBlockProperties.metallic()
                .noOcclusion()
                .isViewBlocking((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isRedstoneConductor((state, level, pos) -> false)
                .isValidSpawn((state, level, pos, entity) -> false);
    }
}
