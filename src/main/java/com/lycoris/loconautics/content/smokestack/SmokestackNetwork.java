package com.lycoris.loconautics.content.smokestack;

import com.lycoris.loconautics.content.boiler.BoilerAttach;
import com.lycoris.loconautics.content.boiler.slant.SlantSide;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SmokestackNetwork {
    private SmokestackNetwork() {
    }

    public static List<BlockPos> members(LevelReader level, BlockPos start) {
        return walk(level, start, null, null);
    }

    public static BlockPos base(LevelReader level, BlockPos pos, BlockState self) {
        List<BlockPos> members = walk(level, pos, pos, self);
        BlockPos base = null;
        for (BlockPos at : members) {
            BlockState state = at.equals(pos) ? self : level.getBlockState(at);
            if (state.getBlock() instanceof SmokestackBlock && !members.contains(at.below())
                    && (base == null || outranks(level, at, base))) {
                base = at;
            }
        }
        return base;
    }

    private static boolean outranks(LevelReader level, BlockPos at, BlockPos base) {
        boolean onHost = BoilerAttach.isHostAt(level, at.below());
        boolean baseOnHost = BoilerAttach.isHostAt(level, base.below());
        return onHost != baseOnHost ? onHost : at.getY() < base.getY();
    }

    private static List<BlockPos> walk(LevelReader level, BlockPos start, BlockPos virtual, BlockState self) {
        List<BlockPos> found = new ArrayList<>();
        if (!level.hasChunkAt(start) || !isPiece(start.equals(virtual) ? self : level.getBlockState(start))) {
            return found;
        }
        int limit = 2 * SmokestackBlock.maxHeight();
        Set<BlockPos> seen = new HashSet<>();
        seen.add(start);
        found.add(start);
        for (int i = 0; i < found.size() && found.size() < limit; i++) {
            BlockPos at = found.get(i);
            BlockState from = at.equals(virtual) ? self : level.getBlockState(at);
            for (Direction dir : Direction.values()) {
                BlockPos next = at.relative(dir);
                if (found.size() < limit && reaches(from, dir) && level.hasChunkAt(next)
                        && linked(from, next.equals(virtual) ? self : level.getBlockState(next)) && seen.add(next)) {
                    found.add(next);
                }
            }
        }
        return found;
    }

    public static List<BlockPos> tops(LevelReader level, List<BlockPos> members) {
        List<BlockPos> tops = new ArrayList<>();
        for (BlockPos at : members) {
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof SmokestackBlock && !state.getValue(SmokestackBlock.STACKED)) {
                tops.add(at);
            }
        }
        return tops;
    }

    private static boolean isPiece(BlockState state) {
        return state.getBlock() instanceof SmokestackSegmentBlock
                || state.getBlock() instanceof SmokestackBlock && !state.getValue(SlantSide.SLANT).isSlanted();
    }

    private static boolean reaches(BlockState state, Direction dir) {
        if (state.getBlock() instanceof SmokestackSegmentBlock) {
            return state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir));
        }
        return dir.getAxis().isVertical();
    }

    private static boolean linked(BlockState from, BlockState to) {
        if (!isPiece(to)) {
            return false;
        }
        if (from.getBlock() instanceof SmokestackSegmentBlock || to.getBlock() instanceof SmokestackSegmentBlock) {
            TrimmedSmokestackBlock type = typeOf(from);
            return type != null && type == typeOf(to);
        }
        return true;
    }

    private static TrimmedSmokestackBlock typeOf(BlockState state) {
        if (state.getBlock() instanceof SmokestackSegmentBlock segment) {
            return segment.stackBlock();
        }
        return state.getBlock() instanceof TrimmedSmokestackBlock trimmed ? trimmed : null;
    }
}
