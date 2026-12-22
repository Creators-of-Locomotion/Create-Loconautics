package com.lycoris.loconautics.content.controls.panel;

import com.lycoris.loconautics.content.headlight.HeadlightBlock;
import com.lycoris.loconautics.content.headlight.HeadlightAlign;
import com.lycoris.loconautics.content.headlight.HeadlightBlockEntity;
import com.lycoris.loconautics.content.headlight.HeadlightPart;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public record PanelTarget(BlockPos pos, @Nullable QuadrantSlot slot) {
    private static final Codec<PanelTarget> FIELDS = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(PanelTarget::pos),
            QuadrantSlot.CODEC.optionalFieldOf("slot").forGetter(target -> Optional.ofNullable(target.slot()))
    ).apply(instance, (pos, slot) -> new PanelTarget(pos, slot.orElse(null))));

    public static final Codec<PanelTarget> CODEC = Codec.withAlternative(FIELDS, BlockPos.CODEC, PanelTarget::new);

    public static final StreamCodec<ByteBuf, PanelTarget> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PanelTarget::pos,
            ByteBufCodecs.VAR_INT, PanelTarget::slotIndex,
            PanelTarget::of);

    public PanelTarget(BlockPos pos) {
        this(pos, null);
    }

    public static PanelTarget of(BlockPos pos, int slotIndex) {
        QuadrantSlot[] slots = QuadrantSlot.values();
        return new PanelTarget(pos, slotIndex > 0 && slotIndex <= slots.length ? slots[slotIndex - 1] : null);
    }

    public static PanelTarget clicked(Level level, BlockPos pos, Vec3 click) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof HeadlightBlock block)
                || !(level.getBlockEntity(pos) instanceof HeadlightBlockEntity light)
                || light.isCentered() || block.type().solo()) {
            return new PanelTarget(pos);
        }
        return new PanelTarget(pos, light.partSlotAt(block.targetedSlot(pos, state, click)));
    }

    public int slotIndex() {
        return slot == null ? 0 : slot.ordinal() + 1;
    }

    public PanelTarget movedTo(BlockPos next) {
        return new PanelTarget(next, slot);
    }

    public boolean gone(Level level) {
        if (!level.isLoaded(pos)) return false;
        if (level.getBlockState(pos).isAir()) return true;
        return slot != null
                && !(level.getBlockEntity(pos) instanceof HeadlightBlockEntity light && light.hasPart(slot));
    }

    public AABB bounds(Level level) {
        BlockState state = level.getBlockState(pos);
        if (slot == null || !(state.getBlock() instanceof HeadlightBlock block)
                || !(level.getBlockEntity(pos) instanceof HeadlightBlockEntity light)) {
            return new AABB(pos);
        }
        HeadlightPart part = light.getPart(slot);
        return block.partBounds(state, part == null ? HeadlightAlign.CORNER : part.align(), slot).move(pos);
    }
}
