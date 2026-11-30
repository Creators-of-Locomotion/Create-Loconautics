package com.lycoris.loconautics.content.block.boltedcasing;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.foundation.ColorOrder;
import com.lycoris.loconautics.foundation.LoconauticsBlockProperties;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.encasing.EncasingRegistry;
import com.simibubi.create.content.fluids.pipes.EncasedPipeBlock;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedCogwheelBlock;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedShaftBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@EventBusSubscriber(modid = LoconauticsConstants.MOD_ID)
public final class BoltedCasings {
    public static final String DEFAULT_COLOR = "industrial";

    public record Variant(DeferredHolder<Block, BoltedCasingBlock> casing,
                          DeferredHolder<Item, BlockItem> item,
                          DeferredHolder<Block, EncasedShaftBlock> shaft,
                          DeferredHolder<Block, EncasedCogwheelBlock> cogwheel,
                          DeferredHolder<Block, EncasedCogwheelBlock> largeCogwheel,
                          DeferredHolder<Block, EncasedPipeBlock> pipe) {
    }

    public static final Map<String, Variant> VARIANTS = registerVariants();

    private BoltedCasings() {}

    public static void init() {}

    public static Variant defaultVariant() {
        return VARIANTS.get(DEFAULT_COLOR);
    }

    @Nullable
    public static String colorOf(ItemStack stack) {
        for (Map.Entry<String, Variant> entry : VARIANTS.entrySet()) {
            if (stack.is(entry.getValue().item().get())) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static Map<String, Variant> registerVariants() {
        Map<String, Variant> variants = new LinkedHashMap<>();
        for (DyeColor dye : ColorOrder.ORDER) {
            variants.put(dye.getSerializedName(), register(dye.getSerializedName(), dye));
        }
        variants.put(DEFAULT_COLOR, register(DEFAULT_COLOR, null));
        return Collections.unmodifiableMap(variants);
    }

    private static Variant register(String color, @Nullable DyeColor dye) {
        String prefix = color + "_bolted_";
        DeferredHolder<Block, BoltedCasingBlock> casing = LoconauticsRegistries.BLOCKS.register(prefix + "casing", () ->
                new BoltedCasingBlock(LoconauticsBlockProperties.metallic(), color, dye));
        return new Variant(casing,
                LoconauticsRegistries.ITEMS.register(prefix + "casing", () ->
                        new BlockItem(casing.get(), new Item.Properties())),
                LoconauticsRegistries.BLOCKS.register(prefix + "encased_shaft", () ->
                        new EncasedShaftBlock(LoconauticsBlockProperties.metallic().noOcclusion(), casing::get)),
                LoconauticsRegistries.BLOCKS.register(prefix + "encased_cogwheel", () ->
                        new EncasedCogwheelBlock(LoconauticsBlockProperties.metallic().noOcclusion(), false, casing::get)),
                LoconauticsRegistries.BLOCKS.register(prefix + "encased_large_cogwheel", () ->
                        new EncasedCogwheelBlock(LoconauticsBlockProperties.metallic().noOcclusion(), true, casing::get)),
                LoconauticsRegistries.BLOCKS.register(prefix + "encased_fluid_pipe", () ->
                        new EncasedPipeBlock(LoconauticsBlockProperties.metallic().noOcclusion(), casing::get)));
    }

    @SubscribeEvent
    public static void addToCreateBlockEntities(BlockEntityTypeAddBlocksEvent event) {
        for (Variant variant : VARIANTS.values()) {
            event.modify(AllBlockEntityTypes.ENCASED_SHAFT.get(), variant.shaft().get());
            event.modify(AllBlockEntityTypes.ENCASED_COGWHEEL.get(), variant.cogwheel().get());
            event.modify(AllBlockEntityTypes.ENCASED_LARGE_COGWHEEL.get(), variant.largeCogwheel().get());
            event.modify(AllBlockEntityTypes.ENCASED_FLUID_PIPE.get(), variant.pipe().get());
        }
    }

    @SubscribeEvent
    public static void addEncasedVariants(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            for (Variant variant : VARIANTS.values()) {
                EncasingRegistry.addVariant(AllBlocks.SHAFT.get(), variant.shaft().get());
                EncasingRegistry.addVariant(AllBlocks.COGWHEEL.get(), variant.cogwheel().get());
                EncasingRegistry.addVariant(AllBlocks.LARGE_COGWHEEL.get(), variant.largeCogwheel().get());
                EncasingRegistry.addVariant(AllBlocks.FLUID_PIPE.get(), variant.pipe().get());
            }
        });
    }
}
