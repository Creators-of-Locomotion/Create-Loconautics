package com.lycoris.loconautics.common.strand;

import com.lycoris.loconautics.common.sable.SchematicLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.UUID;

public final class StrandTemplates {

    private static final ThreadLocal<int[]> PLACING_DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private StrandTemplates() {
    }

    public static void beginPlacing() {
        PLACING_DEPTH.get()[0]++;
    }

    public static void endPlacing() {
        PLACING_DEPTH.get()[0]--;
    }

    public static boolean isPlacing() {
        return PLACING_DEPTH.get()[0] > 0;
    }

    public static boolean linkable(BlockEntity self, BlockPos farPos) {
        return SchematicLinks.sameBody(self.getLevel(), self.getBlockPos(), farPos)
                || SchematicLinks.save(self.getLevel(), self.getBlockPos(), farPos) != null;
    }

    public static CompoundTag record(UUID id, BlockEntity self, BlockPos farPos, CompoundTag data) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", id);
        CompoundTag body = SchematicLinks.sameBody(self.getLevel(), self.getBlockPos(), farPos)
                ? null : SchematicLinks.save(self.getLevel(), self.getBlockPos(), farPos);
        if (body == null) {
            BlockPos delta = farPos.subtract(self.getBlockPos());
            tag.putIntArray("Far", new int[]{delta.getX(), delta.getY(), delta.getZ()});
        } else {
            tag.put("FarBody", body);
        }
        // saving must never load a chunk
        if (self.getLevel().isLoaded(farPos)) {
            tag.putString("FarBlock",
                    BuiltInRegistries.BLOCK.getKey(self.getLevel().getBlockState(farPos).getBlock()).toString());
        }
        tag.put("Data", data);
        return tag;
    }
}
