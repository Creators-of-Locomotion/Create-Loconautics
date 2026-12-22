package com.lycoris.loconautics.content.quadrant;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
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

public abstract class SlotBlockEntity<S extends Enum<S>, P> extends SmartBlockEntity {
    protected final Map<S, P> parts;

    private final Class<S> slotType;

    protected final SlotLinks links;

    protected SlotBlockEntity(Class<S> slotType, BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.slotType = slotType;
        this.parts = new EnumMap<>(slotType);
        this.links = new SlotLinks(this, slotType.getEnumConstants().length);
    }

    public SlotLinks links() {
        return links;
    }

    public boolean hasPartAt(int ordinal) {
        return parts.keySet().stream().anyMatch(slot -> slot.ordinal() == ordinal);
    }

    public void setLink(int ordinal, ItemStack first, ItemStack second) {
        links.set(ordinal, first, second);
        setChanged();
        notifyUpdate();
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level != null) links.registerAll(level);
    }

    @Override
    public void invalidate() {
        if (level != null) links.unregisterAll(level);
        super.invalidate();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) links.unregisterAll(level);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        links.write(tag, registries);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        links.read(tag, registries);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    protected Set<S> footprint(S slot, @Nullable P part) {
        return EnumSet.of(slot);
    }

    protected void onPartRemoved(S slot, P part) {
    }

    public S[] slots() {
        return slotType.getEnumConstants();
    }

    public boolean hasPart(S slot) {
        return parts.containsKey(slot);
    }

    @Nullable
    public P getPart(S slot) {
        return parts.get(slot);
    }

    public int partCount() {
        return parts.size();
    }

    public boolean isOccupied(S slot) {
        return parts.entrySet().stream()
                .anyMatch(entry -> footprint(entry.getKey(), entry.getValue()).contains(slot));
    }

    public boolean fits(S slot, @Nullable P part) {
        return footprint(slot, part).stream().noneMatch(this::isOccupied);
    }

    public boolean isFull() {
        return Arrays.stream(slots()).allMatch(this::isOccupied);
    }

    @Nullable
    public S firstFreeSlot(S preferred) {
        return firstFreeSlot(preferred, null);
    }

    @Nullable
    public S firstFreeSlot(S preferred, @Nullable P part) {
        if (fits(preferred, part)) return preferred;
        for (S slot : slots()) {
            if (fits(slot, part)) return slot;
        }
        return null;
    }

    public boolean putPart(S slot, P part) {
        if (!fits(slot, part)) return false;
        parts.put(slot, part);
        syncSlots();
        return true;
    }

    public boolean removePart(S slot) {
        P removed = parts.remove(slot);
        if (removed == null) return false;
        links.clear(slot.ordinal());
        onPartRemoved(slot, removed);
        syncSlots();
        return true;
    }

    protected void syncSlots() {
        notifyUpdate();
    }
}
