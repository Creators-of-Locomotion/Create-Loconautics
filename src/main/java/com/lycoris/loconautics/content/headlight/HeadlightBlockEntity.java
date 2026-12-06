package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.content.controls.panel.target.PanelSignals;
import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import com.lycoris.loconautics.common.light.LightSettings;
import com.lycoris.loconautics.content.quadrant.QuadrantBlock;
import com.lycoris.loconautics.content.quadrant.QuadrantBlockEntity;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

public class HeadlightBlockEntity extends QuadrantBlockEntity<HeadlightPart> {
    private static final String PARTS_TAG = "Parts";

    private static final String LENS_KEY = "Lens";

    private static final String LIGHT_KEY = "Light";

    public HeadlightBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) {
            HeadlightTracker.add(this);
        }
    }

    public HeadlightType type() {
        return ((HeadlightBlock) getBlockState().getBlock()).type();
    }

    @Override
    protected Set<QuadrantSlot> footprint(QuadrantSlot slot, @Nullable HeadlightPart part) {
        HeadlightType type = type();
        if (type.solo() || (type.column() && centered)) return EnumSet.allOf(QuadrantSlot.class);
        if (!type.column()) return EnumSet.of(slot);
        return EnumSet.of(type.anchor(slot), slot.xOffset == 1 ? QuadrantSlot.TOP_LEFT : QuadrantSlot.TOP_RIGHT);
    }

    public float offsetX(QuadrantSlot slot) {
        return isCentered() ? (float) QuadrantBlock.CENTER_OFFSET : slot.modelX;
    }

    public float offsetZ(QuadrantSlot slot) {
        return isCentered() ? (float) type().centerZ() : slot.modelZ;
    }

    @Nullable
    public QuadrantSlot partSlotAt(QuadrantSlot slot) {
        return parts.keySet().stream()
                .filter(key -> footprint(key, parts.get(key)).contains(slot))
                .findFirst().orElse(null);
    }

    public int power(QuadrantSlot key) {
        if (level == null) return 0;
        return Math.max(level.getBestNeighborSignal(worldPosition),
                PanelSignals.clientAt(level, new PanelTarget(worldPosition, key)));
    }

    public void setLens(QuadrantSlot key, @Nullable DyeColor lens) {
        if (!parts.containsKey(key)) return;
        parts.put(key, new HeadlightPart(lens, parts.get(key).light()));
        setChanged();
        notifyUpdate();
    }

    public void setLight(QuadrantSlot key, LightSettings light) {
        HeadlightPart part = parts.get(key);
        if (part == null) return;
        parts.put(key, new HeadlightPart(part.lens(), light));
        setChanged();
        notifyUpdate();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        CompoundTag slots = new CompoundTag();
        parts.forEach((slot, part) -> {
            CompoundTag entry = new CompoundTag();
            if (part.lens() != null) entry.putString(LENS_KEY, part.lens().getSerializedName());
            entry.put(LIGHT_KEY, part.light().save());
            slots.put(slot.getSerializedName(), entry);
        });
        tag.put(PARTS_TAG, slots);
        tag.putBoolean("Centered", centered);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        centered = tag.getBoolean("Centered");
        parts.clear();
        CompoundTag slots = tag.getCompound(PARTS_TAG);
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            String key = slot.getSerializedName();
            if (!slots.contains(key)) continue;
            CompoundTag entry = slots.getCompound(key);
            DyeColor lens = entry.contains(LENS_KEY) ? DyeColor.byName(entry.getString(LENS_KEY), null) : null;
            parts.put(slot, new HeadlightPart(lens, LightSettings.load(entry.getCompound(LIGHT_KEY))));
        }
    }
}
