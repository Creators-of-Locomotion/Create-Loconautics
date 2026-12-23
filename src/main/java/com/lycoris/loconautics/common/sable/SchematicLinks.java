package com.lycoris.loconautics.common.sable;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.schematic.SubLevelSchematicSerializationContext;
import dev.ryanhcode.sable.api.schematic.SubLevelSchematicSerializationContext.SchematicMapping;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class SchematicLinks {
    private static final String SUB = "Sub";
    private static final String LOCAL = "Local";

    private SchematicLinks() {
    }

    public static boolean sameBody(Level level, BlockPos a, BlockPos b) {
        return Sable.HELPER.getContaining(level, a) == Sable.HELPER.getContaining(level, b);
    }

    @Nullable
    public static CompoundTag save(Level level, BlockPos self, BlockPos target) {
        SubLevelSchematicSerializationContext context = SubLevelSchematicSerializationContext.getCurrentContext();
        if (context == null || context.getType() != SubLevelSchematicSerializationContext.Type.SAVE) {
            return null;
        }
        SubLevel selfBody = Sable.HELPER.getContaining(level, self);
        if (selfBody == null || context.getMapping(selfBody) == null) {
            return null;
        }
        return target(level, self, target);
    }

    // the main body has no mapping
    @Nullable
    public static CompoundTag target(Level level, BlockPos self, BlockPos target) {
        SubLevelSchematicSerializationContext context = SubLevelSchematicSerializationContext.getCurrentContext();
        if (context == null || context.getType() != SubLevelSchematicSerializationContext.Type.SAVE) {
            return null;
        }
        SubLevel targetBody = Sable.HELPER.getContaining(level, target);
        if (targetBody == null || targetBody == Sable.HELPER.getContaining(level, self)) {
            return null;
        }
        SchematicMapping mapping = context.getMapping(targetBody);
        if (mapping == null) {
            return null;
        }
        BlockPos local = mapping.transform().apply(target);
        CompoundTag tag = new CompoundTag();
        tag.putUUID(SUB, mapping.newUUID());
        tag.putIntArray(LOCAL, new int[] {local.getX(), local.getY(), local.getZ()});
        return tag;
    }

    @Nullable
    public static BlockPos place(CompoundTag saved) {
        SubLevelSchematicSerializationContext context = SubLevelSchematicSerializationContext.getCurrentContext();
        int[] local = saved.getIntArray(LOCAL);
        if (context == null || !saved.hasUUID(SUB) || local.length != 3) {
            return null;
        }
        UUID id = saved.getUUID(SUB);
        SchematicMapping mapping = context.getMapping(id);
        return mapping == null ? null : mapping.transform().apply(new BlockPos(local[0], local[1], local[2]));
    }
}
