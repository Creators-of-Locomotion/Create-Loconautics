package com.lycoris.loconautics.compat.copycatsplus;

import com.copycatsplus.copycats.content.copycat.bytes.CopycatByteBlock;
import com.copycatsplus.copycats.foundation.copycat.multistate.IMultiStateCopycatBlockEntity;
import com.copycatsplus.copycats.foundation.copycat.multistate.MaterialItemStorage;
import com.lycoris.loconautics.compat.copycatsplus.CopycatBytes.Donor;
import com.lycoris.loconautics.content.copycatlight.Octant;
import com.simibubi.create.AllBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

final class ByteLink {
    private static final ResourceLocation BYTE_ID = ResourceLocation.fromNamespaceAndPath("copycats", "copycat_byte");

    private ByteLink() {
    }

    static boolean isByteBlock(BlockState state) {
        return state.getBlock() instanceof CopycatByteBlock;
    }

    static boolean isByteItem(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof CopycatByteBlock;
    }

    @Nullable
    static ItemStack byteItem() {
        Item item = BuiltInRegistries.ITEM.get(BYTE_ID);
        return item == Items.AIR ? null : new ItemStack(item);
    }

    @Nullable
    private static Octant octantOf(String name) {
        if (!name.startsWith("top_") && !name.startsWith("bottom_")) return null;
        int y = name.startsWith("top_") ? 1 : 0;
        int z = name.endsWith("southeast") || name.endsWith("southwest") ? 1 : 0;
        int x = name.endsWith("east") ? 1 : 0;
        return Octant.of(x, y, z);
    }

    @Nullable
    static Map<Octant, Donor> parts(Level level, BlockPos pos, BlockState state) {
        Map<Octant, Donor> parts = new EnumMap<>(Octant.class);
        if (!isByteBlock(state)) return parts;
        if (!(level.getBlockEntity(pos) instanceof IMultiStateCopycatBlockEntity multi)) return null;
        MaterialItemStorage storage = multi.getMaterialItemStorage();
        if (storage == null) return null;
        for (Property<?> property : state.getProperties()) {
            if (!(property instanceof BooleanProperty flag) || !state.getValue(flag)) continue;
            Octant octant = octantOf(flag.getName());
            if (octant == null) continue;
            MaterialItemStorage.MaterialItem entry = storage.getMaterialItem(flag.getName());
            BlockState material = entry != null && entry.material() != null
                    ? entry.material() : AllBlocks.COPYCAT_BASE.getDefaultState();
            ItemStack item = entry != null && entry.consumedItem() != null ? entry.consumedItem() : ItemStack.EMPTY;
            parts.put(octant, new Donor(material, item));
        }
        return parts;
    }

    static void clear(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof IMultiStateCopycatBlockEntity multi)) return;
        MaterialItemStorage storage = multi.getMaterialItemStorage();
        if (storage != null) storage.clear();
    }

    static boolean place(Level level, BlockPos pos, BlockState previous, Map<Octant, Donor> parts) {
        Block block = BuiltInRegistries.BLOCK.get(BYTE_ID);
        if (!(block instanceof CopycatByteBlock)) return false;
        BlockState state = block.defaultBlockState();
        for (Property<?> property : state.getProperties()) {
            Octant octant = property instanceof BooleanProperty flag ? octantOf(flag.getName()) : null;
            if (octant != null) state = state.setValue((BooleanProperty) property, parts.containsKey(octant));
        }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED) && previous.hasProperty(BlockStateProperties.WATERLOGGED)) {
            state = state.setValue(BlockStateProperties.WATERLOGGED, previous.getValue(BlockStateProperties.WATERLOGGED));
        }
        level.setBlock(pos, state, 3);
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof IMultiStateCopycatBlockEntity multi)) return true;
        for (Property<?> property : state.getProperties()) {
            Octant octant = property instanceof BooleanProperty flag ? octantOf(flag.getName()) : null;
            Donor donor = octant == null ? null : parts.get(octant);
            if (donor == null || AllBlocks.COPYCAT_BASE.has(donor.material())) continue;
            multi.setMaterial(property.getName(), donor.material());
            multi.setConsumedItem(property.getName(), donor.item());
        }
        return true;
    }
}
