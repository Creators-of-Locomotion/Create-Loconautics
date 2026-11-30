package com.lycoris.loconautics.content.block.seam;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Set;

public class SeamData extends SavedData {
    private static final String SAVE_ID = "loconautics_ct_seams";
    private static final String KEY = "Seams";

    private final Set<Seam> seams = new HashSet<>();

    public static SeamData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(SeamData::new, SeamData::load, null),
                SAVE_ID);
    }

    public Set<Seam> seams() {
        return seams;
    }

    public boolean isSevered(Seam seam) {
        return seams.contains(seam);
    }

    public boolean set(Seam seam, boolean severed) {
        boolean changed = severed ? seams.add(seam) : seams.remove(seam);
        if (changed) setDirty();
        return changed;
    }

    private static SeamData load(CompoundTag tag, HolderLookup.Provider registries) {
        SeamData data = new SeamData();
        ListTag list = tag.getList(KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Seam seam = Seam.read(entry.getLong("P"), entry.getByte("A"));
            if (seam != null) data.seams.add(seam);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Seam seam : seams) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("P", seam.packedPos());
            entry.putByte("A", seam.axis());
            list.add(entry);
        }
        tag.put(KEY, list);
        return tag;
    }
}
