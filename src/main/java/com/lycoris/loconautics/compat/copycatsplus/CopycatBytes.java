package com.lycoris.loconautics.compat.copycatsplus;

import com.lycoris.loconautics.compat.Mods;
import com.lycoris.loconautics.content.copycatlight.Octant;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public final class CopycatBytes {
    public record Donor(BlockState material, ItemStack item) {
    }

    private CopycatBytes() {
    }

    public static boolean isByteBlock(BlockState state) {
        return Mods.COPYCATS_PLUS.isLoaded() && ByteLink.isByteBlock(state);
    }

    public static boolean isByteItem(ItemStack stack) {
        return Mods.COPYCATS_PLUS.isLoaded() && ByteLink.isByteItem(stack);
    }

    @Nullable
    public static ItemStack byteItem() {
        return Mods.COPYCATS_PLUS.isLoaded() ? ByteLink.byteItem() : null;
    }

    @Nullable
    public static Map<Octant, Donor> parts(Level level, BlockPos pos, BlockState state) {
        return Mods.COPYCATS_PLUS.isLoaded() ? ByteLink.parts(level, pos, state) : new EnumMap<>(Octant.class);
    }

    public static void clear(Level level, BlockPos pos) {
        if (Mods.COPYCATS_PLUS.isLoaded()) ByteLink.clear(level, pos);
    }

    public static boolean place(Level level, BlockPos pos, BlockState previous, Map<Octant, Donor> parts) {
        return Mods.COPYCATS_PLUS.isLoaded() && ByteLink.place(level, pos, previous, parts);
    }
}
