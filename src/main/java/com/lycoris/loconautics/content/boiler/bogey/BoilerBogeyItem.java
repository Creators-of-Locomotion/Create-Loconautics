package com.lycoris.loconautics.content.boiler.bogey;

import com.lycoris.loconautics.common.track.Gauge;
import com.lycoris.loconautics.foundation.ui.GuiCroppedItem;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.Map;

public class BoilerBogeyItem extends BlockItem implements GuiCroppedItem {
    private final Gauge gauge;

    public BoilerBogeyItem(Block block, Properties properties) {
        this(block, properties, Gauge.STANDARD);
    }

    public BoilerBogeyItem(Block block, Properties properties, Gauge gauge) {
        super(block, properties);
        this.gauge = gauge;
    }

    public Gauge gauge() {
        return gauge;
    }

    @Override
    public String getDescriptionId() {
        if (gauge == Gauge.STANDARD) {
            return super.getDescriptionId();
        }
        return Util.makeDescriptionId("item", BuiltInRegistries.ITEM.getKey(this));
    }

    @Override
    public void registerBlocks(Map<Block, Item> blockToItemMap, Item item) {
        if (gauge == Gauge.STANDARD) {
            super.registerBlocks(blockToItemMap, item);
        }
    }
}
