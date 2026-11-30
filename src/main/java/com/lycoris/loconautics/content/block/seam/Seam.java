package com.lycoris.loconautics.content.block.seam;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public record Seam(long packedPos, byte axis) {
    private static final double EDGE = 0.1875;

    public static Seam of(BlockPos pos, Direction dir) {
        long here = pos.asLong();
        long there = pos.relative(dir).asLong();
        return new Seam(Math.min(here, there), (byte) dir.getAxis().ordinal());
    }

    public BlockPos pos() {
        return BlockPos.of(packedPos);
    }

    public Direction positive() {
        return Direction.fromAxisAndDirection(Direction.Axis.values()[axis], Direction.AxisDirection.POSITIVE);
    }

    @Nullable
    public static Seam read(long packedPos, byte axis) {
        return axis >= 0 && axis < 3 ? new Seam(packedPos, axis) : null;
    }

    // the shared face is hidden, so the side comes from the hit
    @Nullable
    public static Direction aimed(BlockPos pos, Direction face, Vec3 hit) {
        Vec3 local = hit.subtract(Vec3.atCenterOf(pos));
        Direction best = null;
        double bestReach = 0.5 - EDGE;
        for (Direction dir : Direction.values()) {
            if (dir.getAxis() == face.getAxis()) continue;
            double reach = local.get(dir.getAxis()) * dir.getAxisDirection().getStep();
            if (reach >= bestReach) {
                bestReach = reach;
                best = dir;
            }
        }
        return best;
    }
}
