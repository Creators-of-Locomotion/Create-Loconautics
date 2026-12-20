package com.lycoris.loconautics.content.block.seam;

import com.lycoris.loconautics.network.packets.seam.SeamDeltaPacket;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SeamMoves {
    private SeamMoves() {
    }

    // seams are keyed by position
    public static void carry(ServerLevel from, AssemblyTransform transform, Iterable<BlockPos> blocks) {
        SeamData source = SeamData.get(from);
        if (source.seams().isEmpty()) return;
        Set<Long> moved = new HashSet<>();
        for (BlockPos block : blocks) {
            moved.add(block.asLong());
        }
        List<Seam> left = new ArrayList<>();
        List<Seam> arrived = new ArrayList<>();
        for (Seam seam : source.seams()) {
            BlockPos a = seam.pos();
            BlockPos b = a.relative(seam.positive());
            boolean movedA = moved.contains(a.asLong());
            boolean movedB = moved.contains(b.asLong());
            if (!movedA && !movedB) continue;
            left.add(seam);
            if (!movedA || !movedB) continue;
            BlockPos newA = transform.apply(a);
            Direction dir = Direction.fromDelta(transform.apply(b).getX() - newA.getX(),
                    transform.apply(b).getY() - newA.getY(), transform.apply(b).getZ() - newA.getZ());
            if (dir != null) arrived.add(Seam.of(newA, dir));
        }
        ServerLevel to = transform.getLevel();
        for (Seam seam : left) {
            set(from, source, seam, false);
        }
        SeamData target = SeamData.get(to);
        for (Seam seam : arrived) {
            set(to, target, seam, true);
        }
    }

    private static void set(ServerLevel level, SeamData data, Seam seam, boolean severed) {
        if (data.set(seam, severed)) {
            PacketDistributor.sendToPlayersInDimension(level, new SeamDeltaPacket(level.dimension(), seam, severed));
        }
    }
}
