package com.lycoris.loconautics.common.sable;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkSource;

public final class LoadedArea {
    private LoadedArea() {
    }

    public static boolean isLoaded(Level level, BlockPos center, int range) {
        if (Sable.HELPER.getContaining(level, center) != null) {
            return true;
        }
        if (!level.isAreaLoaded(center, range)) {
            return false;
        }
        if (!level.isClientSide) {
            return true;
        }
        int minY = center.getY() - range;
        int maxY = center.getY() + range;
        if (maxY < level.getMinBuildHeight() || minY >= level.getMaxBuildHeight()) {
            return false;
        }
        int minChunkX = SectionPos.blockToSectionCoord(center.getX() - range);
        int maxChunkX = SectionPos.blockToSectionCoord(center.getX() + range);
        int minChunkZ = SectionPos.blockToSectionCoord(center.getZ() - range);
        int maxChunkZ = SectionPos.blockToSectionCoord(center.getZ() + range);
        ChunkSource chunkSource = level.getChunkSource();
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!chunkSource.hasChunk(chunkX, chunkZ)) {
                    return false;
                }
            }
        }
        return true;
    }
}
