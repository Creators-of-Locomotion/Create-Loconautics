package com.lycoris.loconautics.content.quadrant;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public abstract class QuadrantBlockEntity<P> extends SmartBlockEntity {
    protected final Map<QuadrantSlot, P> parts = new EnumMap<>(QuadrantSlot.class);

    protected boolean centered;

    protected QuadrantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    protected Set<QuadrantSlot> footprint(QuadrantSlot slot, @Nullable P part) {
        return EnumSet.of(slot);
    }

    protected void onSlotMoved(QuadrantSlot from, QuadrantSlot to) {
    }

    protected void onPartRemoved(QuadrantSlot slot, P part) {
    }

    public QuadrantSlot[] slots() {
        return QuadrantSlot.values();
    }

    public boolean hasPart(QuadrantSlot slot) {
        return parts.containsKey(slot);
    }

    @Nullable
    public P getPart(QuadrantSlot slot) {
        return parts.get(slot);
    }

    public int partCount() {
        return parts.size();
    }

    public boolean isOccupied(QuadrantSlot slot) {
        return parts.entrySet().stream()
                .anyMatch(entry -> footprint(entry.getKey(), entry.getValue()).contains(slot));
    }

    public boolean fits(QuadrantSlot slot, @Nullable P part) {
        return footprint(slot, part).stream().noneMatch(this::isOccupied);
    }

    public boolean isFull() {
        return Arrays.stream(slots()).allMatch(this::isOccupied);
    }

    @Nullable
    public QuadrantSlot firstFreeSlot(QuadrantSlot preferred) {
        return firstFreeSlot(preferred, null);
    }

    @Nullable
    public QuadrantSlot firstFreeSlot(QuadrantSlot preferred, @Nullable P part) {
        if (fits(preferred, part)) return preferred;
        for (QuadrantSlot slot : slots()) {
            if (fits(slot, part)) return slot;
        }
        return null;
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

    public boolean putPart(QuadrantSlot slot, P part) {
        return putPart(slot, part, false);
    }

    public boolean removePart(QuadrantSlot slot) {
        P removed = parts.remove(slot);
        if (removed == null) return false;
        onPartRemoved(slot, removed);
        syncSlots();
        return true;
    }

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
