package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.content.controls.panel.target.PanelSignals;
import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import com.lycoris.loconautics.common.light.LightSettings;
import com.lycoris.loconautics.common.light.LightTracker;
import com.lycoris.loconautics.content.quadrant.QuadrantBlock;
import com.lycoris.loconautics.content.quadrant.QuadrantBlockEntity;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.simibubi.create.api.schematic.requirement.SpecialBlockEntityItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class HeadlightBlockEntity extends QuadrantBlockEntity<HeadlightPart>
        implements PartialSafeNBT, SpecialBlockEntityItemRequirement {
    public static final LightTracker<HeadlightBlockEntity> TRACKER = new LightTracker<>();

    private static final String PARTS_TAG = "Parts";

    private static final String LENS_KEY = "Lens";

    private static final String LIGHT_KEY = "Light";

    private static final String ALIGN_KEY = "Align";

    public HeadlightBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) {
            TRACKER.add(this);
        }
    }

    public HeadlightType type() {
        return ((HeadlightBlock) getBlockState().getBlock()).type();
    }

    @Override
    protected Set<QuadrantSlot> footprint(QuadrantSlot slot, @Nullable HeadlightPart part) {
        HeadlightType type = type();
        if (type.solo()) return EnumSet.allOf(QuadrantSlot.class);
        HeadlightAlign align = part == null ? HeadlightAlign.CORNER : part.align();
        Set<QuadrantSlot> base = type.column()
                ? EnumSet.of(type.anchor(slot), slot.xOffset == 1 ? QuadrantSlot.TOP_LEFT : QuadrantSlot.TOP_RIGHT)
                : EnumSet.of(slot);
        return align.spread(base);
    }

    @Override
    public boolean isCentered() {
        return false;
    }

    @Override
    public boolean putPart(QuadrantSlot slot, HeadlightPart part, boolean center) {
        if (!fits(slot, part) && !(!type().solo() && snapToCorner() && fits(slot, part))) return false;
        parts.put(slot, part);
        syncSlots();
        return true;
    }

    private boolean snapToCorner() {
        if (parts.size() != 1) return false;
        QuadrantSlot from = parts.keySet().iterator().next();
        HeadlightPart part = parts.get(from);
        if (part.align() == HeadlightAlign.CORNER) return false;
        QuadrantSlot to = type().anchor(QuadrantSlot.TOP_LEFT);
        parts.clear();
        parts.put(to, new HeadlightPart(part.lens(), part.light(), HeadlightAlign.CORNER));
        links.move(from.ordinal(), to.ordinal());
        onSlotMoved(from, to);
        return true;
    }

    public float offsetX(QuadrantSlot slot) {
        HeadlightPart part = parts.get(slot);
        return part != null && part.align().centersX ? (float) QuadrantBlock.CENTER_OFFSET : slot.modelX;
    }

    public float offsetZ(QuadrantSlot slot) {
        HeadlightPart part = parts.get(slot);
        return part != null && part.align().centersZ ? (float) type().centerZ() : slot.modelZ;
    }

    @Nullable
    public QuadrantSlot partSlotAt(QuadrantSlot slot) {
        return parts.keySet().stream()
                .filter(key -> footprint(key, parts.get(key)).contains(slot))
                .findFirst().orElseGet(() -> parts.size() == 1 ? parts.keySet().iterator().next() : null);
    }

    public int power(QuadrantSlot key) {
        if (level == null) return 0;
        return Math.max(Math.max(level.getBestNeighborSignal(worldPosition),
                PanelSignals.clientAt(level, new PanelTarget(worldPosition, key))), links.power(key.ordinal()));
    }

    public void setLens(QuadrantSlot key, @Nullable DyeColor lens) {
        if (!parts.containsKey(key)) return;
        HeadlightPart old = parts.get(key);
        parts.put(key, new HeadlightPart(lens, old.light(), old.align()));
        setChanged();
        notifyUpdate();
    }

    public void setLight(QuadrantSlot key, LightSettings light) {
        HeadlightPart part = parts.get(key);
        if (part == null) return;
        parts.put(key, new HeadlightPart(part.lens(), light, part.align()));
        setChanged();
        notifyUpdate();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        writeParts(tag);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        writeParts(tag);
        links.write(tag, registries);
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state) {
        if (parts.size() < 2) return ItemRequirement.NONE;
        List<ItemStack> needed = new ArrayList<>();
        for (int i = 1; i < parts.size(); i++) needed.add(new ItemStack(state.getBlock()));
        return new ItemRequirement(ItemUseType.CONSUME, needed);
    }

    private void writeParts(CompoundTag tag) {
        CompoundTag slots = new CompoundTag();
        parts.forEach((slot, part) -> {
            CompoundTag entry = new CompoundTag();
            if (part.lens() != null) entry.putString(LENS_KEY, part.lens().getSerializedName());
            entry.put(LIGHT_KEY, part.light().save());
            if (part.align() != HeadlightAlign.CORNER) entry.putString(ALIGN_KEY, part.align().getSerializedName());
            slots.put(slot.getSerializedName(), entry);
        });
        tag.put(PARTS_TAG, slots);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        boolean legacyCenter = tag.getBoolean("Centered");
        parts.clear();
        CompoundTag slots = tag.getCompound(PARTS_TAG);
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            String key = slot.getSerializedName();
            if (!slots.contains(key)) continue;
            CompoundTag entry = slots.getCompound(key);
            DyeColor lens = entry.contains(LENS_KEY) ? DyeColor.byName(entry.getString(LENS_KEY), null) : null;
            HeadlightAlign align = entry.contains(ALIGN_KEY) ? HeadlightAlign.byName(entry.getString(ALIGN_KEY))
                    : legacyCenter ? HeadlightAlign.CENTER : HeadlightAlign.CORNER;
            parts.put(slot, new HeadlightPart(lens, LightSettings.load(entry.getCompound(LIGHT_KEY)), align));
        }
    }
}
