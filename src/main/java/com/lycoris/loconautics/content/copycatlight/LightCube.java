package com.lycoris.loconautics.content.copycatlight;

import com.lycoris.loconautics.common.light.LightSettings;
import com.simibubi.create.AllBlocks;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public record LightCube(BlockState material, ItemStack item, Direction facing, LightSettings light,
                        @Nullable DyeColor lens, boolean plain) {
    public LightCube(Direction facing) {
        this(AllBlocks.COPYCAT_BASE.getDefaultState(), ItemStack.EMPTY, facing, LightSettings.DEFAULT, null, false);
    }

    public static LightCube plain(BlockState material, ItemStack item) {
        return new LightCube(material, item.copyWithCount(Math.min(1, item.getCount())), Direction.NORTH, LightSettings.DEFAULT, null, true);
    }

    public boolean hasMaterial() {
        return !AllBlocks.COPYCAT_BASE.has(material);
    }

    public LightCube withMaterial(BlockState state, ItemStack stack) {
        return new LightCube(state, stack.copyWithCount(1), facing, light, lens, plain);
    }

    public LightCube bare() {
        return new LightCube(AllBlocks.COPYCAT_BASE.getDefaultState(), ItemStack.EMPTY, facing, light, lens, plain);
    }

    public LightCube withFacing(Direction next) {
        return new LightCube(material, item, next, light, lens, plain);
    }

    public LightCube withLens(@Nullable DyeColor color) {
        return new LightCube(material, item, facing, light, color, plain);
    }

    public CompoundTag save(HolderLookup.Provider registries, boolean safe) {
        CompoundTag tag = new CompoundTag();
        tag.put("Material", NbtUtils.writeBlockState(material));
        if (!item.isEmpty()) {
            ItemStack stored = safe ? new ItemStack(item.getItemHolder(), 1, DataComponentPatch.EMPTY) : item;
            tag.put("Item", stored.save(registries));
        }
        tag.putByte("Facing", (byte) facing.get3DDataValue());
        tag.put("Light", light.save());
        if (lens != null) tag.putString("Lens", lens.getSerializedName());
        if (plain) tag.putBoolean("Plain", true);
        return tag;
    }

    public static LightCube load(CompoundTag tag, HolderLookup.Provider registries) {
        BlockState material = tag.contains("Material")
                ? NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Material"))
                : AllBlocks.COPYCAT_BASE.getDefaultState();
        if (material.isAir()) material = AllBlocks.COPYCAT_BASE.getDefaultState();
        ItemStack item = tag.contains("Item") ? ItemStack.parseOptional(registries, tag.getCompound("Item"))
                : ItemStack.EMPTY;
        return new LightCube(material, item, Direction.from3DDataValue(tag.getByte("Facing")),
                LightSettings.load(tag.getCompound("Light")),
                tag.contains("Lens") ? DyeColor.byName(tag.getString("Lens"), null) : null, tag.getBoolean("Plain"));
    }
}
