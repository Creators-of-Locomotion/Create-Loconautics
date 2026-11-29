package com.lycoris.loconautics.content.dashboard;

import com.lycoris.loconautics.content.controls.panel.PanelSlot;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

public class DashboardBlockEntity extends GaugeBlockEntity {

    private static final PanelSlot[] SLOTS = {PanelSlot.TOP_RIGHT, PanelSlot.TOP_LEFT};

    private static final String SHOWN_TAG = "ShownItems";

    private static final int TURNS = 8;

    private final Map<PanelSlot, ShownItem> shown = new EnumMap<>(PanelSlot.class);

    public record ShownItem(ItemStack stack, int turn) {}

    public DashboardBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public PanelSlot[] slots() {
        return SLOTS;
    }

    @Nullable
    public ShownItem shownItem(PanelSlot slot) {
        return shown.get(slot);
    }

    public Collection<ShownItem> shownItems() {
        return shown.values();
    }

    public boolean showItem(PanelSlot slot, ItemStack stack) {
        if (hasPart(slot) || shown.containsKey(slot)) return false;
        shown.put(slot, new ShownItem(stack.copyWithCount(1), 0));
        notifyUpdate();
        return true;
    }

    public void turnItem(PanelSlot slot) {
        ShownItem item = shown.get(slot);
        if (item == null) return;
        shown.put(slot, new ShownItem(item.stack(), (item.turn() + 1) % TURNS));
        notifyUpdate();
    }

    public ItemStack takeItem(PanelSlot slot) {
        ShownItem item = shown.remove(slot);
        if (item == null) return ItemStack.EMPTY;
        notifyUpdate();
        return item.stack();
    }

    @Override
    public boolean isFull() {
        return partCount() + shown.size() >= SLOTS.length;
    }

    @Nullable
    @Override
    public PanelSlot firstFreeSlot(PanelSlot preferred) {
        if (isFree(preferred)) return preferred;
        for (PanelSlot slot : SLOTS) {
            if (isFree(slot)) return slot;
        }
        return null;
    }

    private boolean isFree(PanelSlot slot) {
        return !hasPart(slot) && !shown.containsKey(slot);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        CompoundTag items = new CompoundTag();
        shown.forEach((slot, item) -> {
            CompoundTag entry = (CompoundTag) item.stack().save(registries);
            entry.putInt("Turn", item.turn());
            items.put(slot.getSerializedName(), entry);
        });
        tag.put(SHOWN_TAG, items);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        shown.clear();
        CompoundTag items = tag.getCompound(SHOWN_TAG);
        for (PanelSlot slot : SLOTS) {
            CompoundTag entry = items.getCompound(slot.getSerializedName());
            ItemStack stack = ItemStack.parseOptional(registries, entry);
            if (!stack.isEmpty()) shown.put(slot, new ShownItem(stack, entry.getInt("Turn") % TURNS));
        }
    }
}
