package com.lycoris.loconautics.network;

import com.simibubi.create.foundation.utility.AdventureUtil;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

public final class PacketTargets {

    private static final double STATION_REACH = 20.0;

    private PacketTargets() {
    }

    // a controller mounted on a train lives in a sable sub level, so the real world lookup misses it
    @Nullable
    public static <T extends BlockEntity> T blockEntity(Level level, BlockPos pos, Class<T> type) {
        BlockEntity be = level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
        if (!type.isInstance(be)) {
            SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
            be = subLevel == null ? null : subLevel.getLevel().getBlockEntity(pos);
        }
        return type.isInstance(be) ? type.cast(be) : null;
    }

    // the four checks create runs on its config packets, adventure players can still use what they cannot edit
    @Nullable
    public static <T extends BlockEntity> T usable(ServerPlayer player, BlockPos pos, Class<T> type) {
        return target(player, pos, type, false);
    }

    @Nullable
    public static <T extends BlockEntity> T editable(ServerPlayer player, BlockPos pos, Class<T> type) {
        return target(player, pos, type, true);
    }

    @Nullable
    private static <T extends BlockEntity> T target(ServerPlayer player, BlockPos pos, Class<T> type, boolean edit) {
        if (player.isSpectator() || edit && AdventureUtil.isAdventure(player)) return null;
        T be = blockEntity(player.level(), pos, type);
        return be != null && withinReach(player, be) ? be : null;
    }

    public static boolean finite(float v) {
        return Float.isFinite(v);
    }

    // a panel riding a train sits in a sub level, so its own position has to be lifted into world space first
    public static boolean withinReach(ServerPlayer player, BlockEntity be) {
        Vec3 world = Vec3.atCenterOf(be.getBlockPos());
        SubLevel sub = Sable.HELPER.getContaining(be);
        if (sub != null) {
            Vector3d lifted = sub.logicalPose().transformPosition(
                    new Vector3d(world.x, world.y, world.z), new Vector3d());
            world = new Vec3(lifted.x, lifted.y, lifted.z);
        }
        return player.position().closerThan(world, 12.0);
    }

    // same gate as creates station packets, plus the sub level lift for a station riding a host
    public static boolean canEditStation(ServerPlayer player, BlockPos pos) {
        if (player.isSpectator() || AdventureUtil.isAdventure(player)) return false;
        Level level = player.level();
        return level.isLoaded(pos) && player.position().closerThan(lifted(level, pos), STATION_REACH);
    }

    // blocks on a train sit in sable plot space
    public static boolean withinBlockReach(ServerPlayer player, BlockPos pos) {
        Level level = player.level();
        return level.isLoaded(pos) && player.getEyePosition()
                .closerThan(lifted(level, pos), player.blockInteractionRange() + 2.0);
    }

    private static Vec3 lifted(Level level, BlockPos pos) {
        Vec3 world = Vec3.atCenterOf(pos);
        SubLevel sub = Sable.HELPER.getContaining(level, pos);
        if (sub == null) return world;
        Vector3d lifted = sub.logicalPose().transformPosition(new Vector3d(world.x, world.y, world.z), new Vector3d());
        return new Vec3(lifted.x, lifted.y, lifted.z);
    }
}
