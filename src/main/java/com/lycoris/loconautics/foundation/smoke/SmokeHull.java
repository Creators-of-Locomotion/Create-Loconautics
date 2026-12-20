package com.lycoris.loconautics.foundation.smoke;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

public final class SmokeHull {
    private static final double REACH = 1.0;
    private static final double SUB_STEP = 0.4;
    private static final int MAX_STEPS = 8;

    private SmokeHull() {
    }

    public static void resolve(Level level, Vector3d from, Vector3d to) {
        BoundingBox3d bounds = new BoundingBox3d(
                Math.min(from.x, to.x) - REACH, Math.min(from.y, to.y) - REACH, Math.min(from.z, to.z) - REACH,
                Math.max(from.x, to.x) + REACH, Math.max(from.y, to.y) + REACH, Math.max(from.z, to.z) + REACH);
        for (SubLevel sub : Sable.HELPER.getAllIntersecting(level, bounds)) {
            Pose3dc before = sub.lastPose();
            Pose3dc after = sub.logicalPose();
            Vector3d start = before.transformPositionInverse(from, new Vector3d());
            Vector3d end = after.transformPositionInverse(to, new Vector3d());
            if (solidAt(sub.getLevel(), start) || !marchBlocked(sub.getLevel(), start, end)) {
                continue;
            }
            after.transformPosition(end, to);
        }
    }

    private static boolean marchBlocked(Level plot, Vector3d start, Vector3d end) {
        double longest = Math.max(Math.abs(end.x - start.x), Math.max(Math.abs(end.y - start.y), Math.abs(end.z - start.z)));
        int steps = Mth.clamp((int) Math.ceil(longest / SUB_STEP), 1, MAX_STEPS);
        Vector3d at = new Vector3d(start);
        boolean blocked = false;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double x = Mth.lerp(t, start.x, end.x);
            double y = Mth.lerp(t, start.y, end.y);
            double z = Mth.lerp(t, start.z, end.z);
            if (solidAt(plot, x, at.y, at.z)) blocked = true; else at.x = x;
            if (solidAt(plot, at.x, y, at.z)) blocked = true; else at.y = y;
            if (solidAt(plot, at.x, at.y, z)) blocked = true; else at.z = z;
        }
        end.set(at);
        return blocked;
    }

    private static boolean solidAt(Level plot, Vector3d p) {
        return solidAt(plot, p.x, p.y, p.z);
    }

    private static boolean solidAt(Level plot, double x, double y, double z) {
        BlockPos cell = BlockPos.containing(x, y, z);
        BlockState state = plot.getBlockState(cell);
        return state.isCollisionShapeFullBlock(plot, cell);
    }
}
