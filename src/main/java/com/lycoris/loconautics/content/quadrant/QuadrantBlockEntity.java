package com.lycoris.loconautics.content.quadrant;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public abstract class QuadrantBlockEntity<P> extends SlotBlockEntity<QuadrantSlot, P> {
    protected boolean centered;

    protected QuadrantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(QuadrantSlot.class, type, pos, state);
    }

    protected void onSlotMoved(QuadrantSlot from, QuadrantSlot to) {
    }

    public boolean isCentered() {
        return centered && parts.size() == 1;
    }

    @Nullable
    public QuadrantSlot soleSlot() {
        return isCentered() ? parts.keySet().iterator().next() : null;
    }

    private void vacateCenter(QuadrantSlot incoming) {
        QuadrantSlot sole = soleSlot();
        centered = false;
        if (sole == null || sole == QuadrantSlot.TOP_LEFT || incoming == QuadrantSlot.TOP_LEFT) return;
        parts.put(QuadrantSlot.TOP_LEFT, parts.remove(sole));
        links.move(sole.ordinal(), QuadrantSlot.TOP_LEFT.ordinal());
        onSlotMoved(sole, QuadrantSlot.TOP_LEFT);
    }

    public boolean putPart(QuadrantSlot slot, P part, boolean center) {
        boolean wasCentered = centered;
        if (parts.isEmpty()) centered = center;
        if (!fits(slot, part)) {
            centered = wasCentered;
            return false;
        }
        vacateCenter(slot);
        if (parts.isEmpty()) centered = center;
        parts.put(slot, part);
        syncSlots();
        return true;
    }

    @Override
    public boolean putPart(QuadrantSlot slot, P part) {
        return putPart(slot, part, false);
    }

    @Override
    protected void syncSlots() {
        if (level == null) return;
        BlockState state = getBlockState();
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            if (!state.hasProperty(slot.property())) continue;
            state = state.setValue(slot.property(), isOccupied(slot));
        }
        if (state != getBlockState()) {
            level.setBlock(worldPosition, state, 3);
        }
        notifyUpdate();
    }
}
