package com.lycoris.loconautics.content.boiler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public final class BoilerTankGuard {
    private static final int CACHE_TICKS = 20;

    private long checkedAt = Long.MIN_VALUE;
    private boolean touching;

    public boolean accepts(@Nullable Level level, FluidStack stack, Supplier<Iterable<BlockPos>> cells) {
        if (level == null || stack.getFluid() == Fluids.WATER) return true;
        long now = level.getGameTime();
        if (now - checkedAt >= CACHE_TICKS) {
            checkedAt = now;
            touching = touchesBoiler(level, cells.get());
        }
        return !touching;
    }

    public static boolean isBoilerPart(BlockState state) {
        return state.is(BoilerTags.BOILER_FIREBOX) || state.is(BoilerTags.BOILER_BODY);
    }

    private static boolean touchesBoiler(Level level, Iterable<BlockPos> cells) {
        for (BlockPos cell : cells) {
            for (Direction dir : Direction.values()) {
                BlockPos next = cell.relative(dir);
                if (level.isLoaded(next) && isBoilerPart(level.getBlockState(next))) return true;
            }
        }
        return false;
    }
}
