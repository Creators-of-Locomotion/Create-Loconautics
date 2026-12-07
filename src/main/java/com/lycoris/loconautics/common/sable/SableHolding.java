package com.lycoris.loconautics.common.sable;

import com.lycoris.loconautics.mixin.sable.SubLevelHoldingChunkMapAccessor;
import com.lycoris.loconautics.trainphysics.state.SableTrainPersistence;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SableHolding {
    private SableHolding() {
    }

    @Nullable
    public static ChunkPos filedUnder(SubLevelHoldingChunkMap map, UUID subId) {
        for (SubLevelHoldingChunk chunk : chunks(map)) {
            for (HoldingSubLevel held : chunk.getLoadedHoldingSubLevels()) {
                if (held.data().uuid().equals(subId)) {
                    return chunk.getChunkPos();
                }
            }
        }
        return null;
    }

    // sable only searches one chunk
    public static void gatherPartners(ServerLevel level, SubLevelHoldingChunk home, Map<UUID, HoldingSubLevel> held) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || held.isEmpty()) {
            return;
        }
        List<UUID> missing = new ArrayList<>();
        for (HoldingSubLevel record : held.values()) {
            List<UUID> partners = record.data().dependencies();
            if (partners == null || !SableTrainPersistence.ownsBody(record.data().uuid())) {
                continue;
            }
            for (UUID partner : partners) {
                if (!held.containsKey(partner) && container.getSubLevel(partner) == null) {
                    missing.add(partner);
                }
            }
        }
        for (UUID partner : missing) {
            move(container.getHoldingChunkMap(), home, partner);
        }
    }

    private static void move(SubLevelHoldingChunkMap map, SubLevelHoldingChunk home, UUID subId) {
        for (SubLevelHoldingChunk chunk : chunks(map)) {
            if (chunk == home) {
                continue;
            }
            Iterator<HoldingSubLevel> records = chunk.getLoadedHoldingSubLevels().iterator();
            while (records.hasNext()) {
                HoldingSubLevel record = records.next();
                if (record.data().uuid().equals(subId)) {
                    records.remove();
                    home.acceptHoldingSubLevel(record);
                    return;
                }
            }
        }
    }

    private static Iterable<SubLevelHoldingChunk> chunks(SubLevelHoldingChunkMap map) {
        return ((SubLevelHoldingChunkMapAccessor) map).loconautics$loadedHoldingChunks().values();
    }
}
