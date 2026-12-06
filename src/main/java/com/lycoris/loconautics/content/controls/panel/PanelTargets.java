package com.lycoris.loconautics.content.controls.panel;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Arrays;
import java.util.List;

public final class PanelTargets {
    public static final int MAX = 8;

    public static final String KEY = "Targets";

    // items bound before parts could hold several carry a single position
    public static final Codec<List<BlockPos>> CODEC =
            Codec.withAlternative(BlockPos.CODEC.listOf(), BlockPos.CODEC, List::of);

    public static final StreamCodec<ByteBuf, List<BlockPos>> STREAM_CODEC =
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX));

    private PanelTargets() {
    }

    public static List<BlockPos> read(CompoundTag tag, String oldKey) {
        if (tag.contains(KEY)) return Arrays.stream(tag.getLongArray(KEY)).limit(MAX).mapToObj(BlockPos::of).toList();
        return tag.contains(oldKey) ? List.of(BlockPos.of(tag.getLong(oldKey))) : List.of();
    }

    public static void write(CompoundTag tag, List<BlockPos> targets) {
        if (!targets.isEmpty()) tag.putLongArray(KEY, targets.stream().mapToLong(BlockPos::asLong).toArray());
    }
}
