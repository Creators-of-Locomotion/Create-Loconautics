package com.lycoris.loconautics.compat.create.patch;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class WorldActorUtil {

    private WorldActorUtil() {}

    static Direction snapToCardinal(Vec3 v) {
        double ax = Math.abs(v.x()), ay = Math.abs(v.y()), az = Math.abs(v.z());
        if (ay >= ax && ay >= az) return v.y() > 0 ? Direction.UP : Direction.DOWN;
        if (ax >= az) return v.x() > 0 ? Direction.EAST : Direction.WEST;
        return v.z() > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    record ActorKey(ResourceKey<Level> dimension, UUID subLevelId, long localPos) {
    }

    record ForwardMotion(Vec3 worldCenter, Direction worldFacing, Direction worldUp) {
    }

    @Nullable
    static ForwardMotion advanced(ServerSubLevel subLevel, ServerLevel world, BlockPos localPos,
                                  Direction localFacing, Map<ActorKey, Vec3> lastCenter) {
        Vec3 localCenter = Vec3.atCenterOf(localPos);
        Vec3 worldCenter = subLevel.logicalPose().transformPosition(localCenter);
        Vec3 worldAhead = subLevel.logicalPose().transformPosition(
                localCenter.add(localFacing.getStepX(), 0, localFacing.getStepZ()));
        Vec3 worldAbove = subLevel.logicalPose().transformPosition(localCenter.add(0, 1, 0));

        Direction worldFacing = snapToCardinal(worldAhead.subtract(worldCenter));
        Direction worldUp = snapToCardinal(worldAbove.subtract(worldCenter));

        Vec3 prev = lastCenter.put(new ActorKey(world.dimension(), subLevel.getUniqueId(), localPos.asLong()), worldCenter);
        if (prev == null) return null;
        if (worldCenter.distanceToSqr(prev) < 1e-6) return null;

        Vec3 facingVec = new Vec3(worldFacing.getStepX(), worldFacing.getStepY(), worldFacing.getStepZ());
        if (worldCenter.subtract(prev).dot(facingVec) <= 0) return null;

        return new ForwardMotion(worldCenter, worldFacing, worldUp);
    }

    static void retainLive(Map<ActorKey, Vec3> lastCenter, ServerLevel world, Set<UUID> liveSubLevels) {
        lastCenter.keySet().removeIf(key -> key.dimension().equals(world.dimension())
                && !liveSubLevels.contains(key.subLevelId()));
    }
}
