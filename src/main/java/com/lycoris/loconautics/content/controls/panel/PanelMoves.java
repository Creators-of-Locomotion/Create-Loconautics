package com.lycoris.loconautics.content.controls.panel;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class PanelMoves {
    private static final Set<PanelBlockEntity> LOADED = ConcurrentHashMap.newKeySet();

    private PanelMoves() {
    }

    static void track(PanelBlockEntity panel) {
        LOADED.add(panel);
    }

    static void forget(PanelBlockEntity panel) {
        LOADED.remove(panel);
    }

    public static void moved(ServerLevel from, SubLevelAssemblyHelper.AssemblyTransform transform,
                             Iterable<BlockPos> blocks) {
        ServerLevel to = transform.getLevel();
        Map<BlockPos, BlockPos> moves = new HashMap<>();
        for (BlockPos block : blocks) {
            moves.put(block.immutable(), transform.apply(block));
        }
        Set<PanelBlockEntity> carried = new HashSet<>();
        moves.forEach((old, next) -> {
            if (!(to.getBlockEntity(next) instanceof PanelBlockEntity panel)) return;
            carried.add(panel);
            BlockPos shift = next.subtract(old);
            // the panel saves its targets relative to itself, so they arrive shifted along with it
            panel.retarget(pos -> {
                BlockPos original = pos.subtract(shift);
                return moves.getOrDefault(original, original);
            });
        });
        if (from != to) return;
        LOADED.stream()
                .filter(panel -> panel.getLevel() == to && !panel.isRemoved() && !carried.contains(panel))
                .forEach(panel -> panel.retarget(pos -> moves.getOrDefault(pos, pos)));
    }

    public static void clear() {
        LOADED.clear();
    }
}
