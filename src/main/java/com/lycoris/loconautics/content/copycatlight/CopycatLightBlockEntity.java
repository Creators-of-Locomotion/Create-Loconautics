package com.lycoris.loconautics.content.copycatlight;

import com.lycoris.loconautics.common.copycat.CopycatDonorSource;
import com.lycoris.loconautics.common.light.LightTracker;
import com.lycoris.loconautics.content.quadrant.SlotBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.simibubi.create.api.schematic.requirement.SpecialBlockEntityItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.world.AuxiliaryLightManager;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class CopycatLightBlockEntity extends SlotBlockEntity<Octant, LightCube>
        implements PartialSafeNBT, CopycatDonorSource, SpecialBlockEntityItemRequirement {
    public static final ModelProperty<Map<Octant, LightCube>> CUBES = new ModelProperty<>();
    public static final ModelProperty<Integer> LIT = new ModelProperty<>();

    public static final LightTracker<CopycatLightBlockEntity> TRACKER = new LightTracker<>();

    private int signal;

    public CopycatLightBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(Octant.class, type, pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) TRACKER.add(this);
        updateLight();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        TRACKER.remove(this);
    }

    @Override
    public BlockState donor() {
        for (LightCube cube : parts.values()) {
            if (cube.hasMaterial()) return cube.material();
        }
        return AllBlocks.COPYCAT_BASE.getDefaultState();
    }

    public int signal() {
        return signal;
    }

    public int power(Octant octant) {
        return Math.max(signal, links.power(octant.ordinal()));
    }

    public int partMask() {
        int mask = 0;
        for (Octant octant : parts.keySet()) mask |= 1 << octant.ordinal();
        return mask;
    }

    public int litMask() {
        int mask = 0;
        for (Octant octant : parts.keySet()) {
            if (!parts.get(octant).plain() && power(octant) > 0) mask |= 1 << octant.ordinal();
        }
        return mask;
    }

    public void setSignal(int value) {
        if (value == signal) return;
        signal = value;
        notifyUpdate();
    }

    @Override
    protected void syncSlots() {
        super.syncSlots();
        updateLight();
    }

    private void updateLight() {
        if (level == null) return;
        AuxiliaryLightManager manager = level.getAuxLightManager(worldPosition);
        if (manager == null) return;
        int emission = 0;
        for (LightCube cube : parts.values()) {
            if (cube.hasMaterial()) emission = Math.max(emission, cube.material().getLightEmission(level, worldPosition));
        }
        if (manager.getLightAt(worldPosition) == emission) return;
        manager.setLightAt(worldPosition, emission);
        level.getLightEngine().checkBlock(worldPosition);
    }

    public void discard(Octant octant) {
        if (parts.remove(octant) == null) return;
        links.clear(octant.ordinal());
        syncSlots();
    }

    public void replace(Octant octant, LightCube cube) {
        parts.put(octant, cube);
        syncSlots();
    }

    @Override
    protected void onPartRemoved(Octant slot, LightCube part) {
        if (level == null || part.item().isEmpty()) return;
        Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5, part.item().copy());
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(CUBES, new EnumMap<>(parts)).with(LIT, litMask()).build();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        writeCubes(tag, registries, false);
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state) {
        CopycatLightBlock block = (CopycatLightBlock) state.getBlock();
        List<ItemStack> needed = new ArrayList<>();
        boolean first = true;
        for (LightCube cube : parts.values()) {
            if (!first) needed.add(block.itemFor(cube));
            first = false;
            if (!cube.item().isEmpty()) needed.add(cube.item().copyWithCount(1));
        }
        return needed.isEmpty() ? ItemRequirement.NONE : new ItemRequirement(ItemUseType.CONSUME, needed);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        writeCubes(tag, registries, true);
        links.write(tag, registries);
    }

    private void writeCubes(CompoundTag tag, HolderLookup.Provider registries, boolean safe) {
        ListTag list = new ListTag();
        parts.forEach((octant, cube) -> {
            CompoundTag entry = cube.save(registries, safe);
            entry.putByte("Octant", (byte) octant.ordinal());
            list.add(entry);
        });
        tag.put("Cubes", list);
        if (!safe) tag.putInt("Signal", signal);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        parts.clear();
        for (Tag raw : tag.getList("Cubes", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            parts.put(Octant.values()[entry.getByte("Octant") & 7], LightCube.load(entry, registries));
        }
        signal = tag.getInt("Signal");
        updateLight();
        if (clientPacket) {
            requestModelDataUpdate();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 16);
        }
    }
}
