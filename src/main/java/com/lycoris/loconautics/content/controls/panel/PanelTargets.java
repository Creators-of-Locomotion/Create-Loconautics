package com.lycoris.loconautics.content.controls.panel;

import java.util.stream.IntStream;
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

    public static final String SLOTS_KEY = "TargetSlots";

    // items bound before parts could hold several carry a single position
    public static final Codec<List<PanelTarget>> CODEC = Codec.withAlternative(
            PanelTarget.CODEC.listOf(), BlockPos.CODEC, pos -> List.of(new PanelTarget(pos)));

    public static final StreamCodec<ByteBuf, List<PanelTarget>> STREAM_CODEC =
            PanelTarget.STREAM_CODEC.apply(ByteBufCodecs.list(MAX));

    private PanelTargets() {
    }

    public static List<PanelTarget> read(CompoundTag tag, String oldKey) {
        if (!tag.contains(KEY)) {
            return tag.contains(oldKey) ? List.of(new PanelTarget(BlockPos.of(tag.getLong(oldKey)))) : List.of();
        }
        return withSlots(tag, Arrays.stream(tag.getLongArray(KEY)).mapToObj(BlockPos::of).toList());
    }

    public static List<PanelTarget> withSlots(CompoundTag tag, List<BlockPos> positions) {
        byte[] slots = tag.getByteArray(SLOTS_KEY);
        return IntStream.range(0, Math.min(positions.size(), MAX))
                .mapToObj(i -> PanelTarget.of(positions.get(i), i < slots.length ? slots[i] : 0))
                .toList();
    }

    public static void write(CompoundTag tag, List<PanelTarget> targets) {
        if (targets.isEmpty()) return;
        tag.putLongArray(KEY, targets.stream().mapToLong(target -> target.pos().asLong()).toArray());
        writeSlots(tag, targets);
    }

    public static void writeSlots(CompoundTag tag, List<PanelTarget> targets) {
        tag.remove(SLOTS_KEY);
        if (targets.stream().allMatch(target -> target.slot() == null)) return;
        byte[] slots = new byte[targets.size()];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = (byte) targets.get(i).slotIndex();
        }
        tag.putByteArray(SLOTS_KEY, slots);
    }
}
