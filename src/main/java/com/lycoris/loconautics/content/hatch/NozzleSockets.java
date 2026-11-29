package com.lycoris.loconautics.content.hatch;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.foundation.ColorOrder;
import com.lycoris.loconautics.foundation.LoconauticsBlockProperties;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

public final class NozzleSockets {
    private NozzleSockets() {}

    public static final String INDUSTRIAL_COLOR = "industrial";

    public static final Map<DyeColor, DeferredHolder<Block, NozzleSocketBlock>> SOCKETS = registerSockets();

    public static final Map<DyeColor, DeferredHolder<Item, BlockItem>> SOCKET_ITEMS = registerItems();

    public static final DeferredHolder<Block, NozzleSocketBlock> INDUSTRIAL = LoconauticsRegistries.BLOCKS.register(
            INDUSTRIAL_COLOR + "_nozzle_socket", () ->
                    new NozzleSocketBlock(LoconauticsBlockProperties.metallic().noOcclusion(), INDUSTRIAL_COLOR));

    public static final DeferredHolder<Item, BlockItem> INDUSTRIAL_ITEM = LoconauticsRegistries.ITEMS.register(
            INDUSTRIAL_COLOR + "_nozzle_socket", () -> new BlockItem(INDUSTRIAL.get(), new Item.Properties().stacksTo(64)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NozzleSocketBlockEntity>>
            SOCKET_BE = LoconauticsRegistries.BLOCK_ENTITIES.register("nozzle_socket", () ->
            BlockEntityType.Builder
                    .of(NozzleSockets::createBE, Stream.concat(SOCKETS.values().stream(), Stream.of(INDUSTRIAL))
                            .map(DeferredHolder::get).toArray(Block[]::new))
                    .build(null));

    public static String socketName(DyeColor color) {
        return color.getSerializedName() + "_nozzle_socket";
    }

    private static Map<DyeColor, DeferredHolder<Block, NozzleSocketBlock>> registerSockets() {
        Map<DyeColor, DeferredHolder<Block, NozzleSocketBlock>> sockets = new LinkedHashMap<>();
        for (DyeColor color : ColorOrder.ORDER) {
            sockets.put(color, LoconauticsRegistries.BLOCKS.register(socketName(color), () ->
                    new NozzleSocketBlock(LoconauticsBlockProperties.metallic().noOcclusion(), color)));
        }
        return Collections.unmodifiableMap(sockets);
    }

    private static Map<DyeColor, DeferredHolder<Item, BlockItem>> registerItems() {
        Map<DyeColor, DeferredHolder<Item, BlockItem>> items = new LinkedHashMap<>();
        for (DyeColor color : ColorOrder.ORDER) {
            items.put(color, LoconauticsRegistries.ITEMS.register(socketName(color), () ->
                    new BlockItem(SOCKETS.get(color).get(), new Item.Properties().stacksTo(64))));
        }
        return Collections.unmodifiableMap(items);
    }

    static NozzleSocketBlockEntity createBE(BlockPos pos, BlockState state) {
        return new NozzleSocketBlockEntity(SOCKET_BE.get(), pos, state);
    }

    public static void init() {
        // old worlds have the industrial socket under its fluid hatch name
        LoconauticsRegistries.BLOCKS.addAlias(LoconauticsConstants.id("fluid_hatch_gray"), INDUSTRIAL.getId());
        LoconauticsRegistries.ITEMS.addAlias(LoconauticsConstants.id("fluid_hatch_gray"), INDUSTRIAL_ITEM.getId());
        LoconauticsRegistries.BLOCK_ENTITIES.addAlias(LoconauticsConstants.id("fluid_hatch"),
                LoconauticsConstants.id("nozzle_socket"));
    }
}
