package com.lycoris.loconautics.client.copycat;

import com.lycoris.loconautics.content.copycatlight.LightCube;
import com.lycoris.loconautics.content.copycatlight.Octant;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.EnumMap;
import java.util.Map;

public final class CopycatLightStacks {
    private static CustomData lastData;
    private static Map<Octant, LightCube> lastCubes = Map.of();

    private CopycatLightStacks() {
    }

    // the cubes saved in a picked or dropped item, empty for a plain one
    public static Map<Octant, LightCube> cubes(ItemStack stack) {
        CustomData data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null || Minecraft.getInstance().level == null) return Map.of();
        if (data == lastData) return lastCubes;
        Map<Octant, LightCube> cubes = new EnumMap<>(Octant.class);
        for (Tag raw : data.copyTag().getList("Cubes", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            cubes.put(Octant.values()[entry.getByte("Octant") & 7],
                    LightCube.load(entry, Minecraft.getInstance().level.registryAccess()));
        }
        lastData = data;
        lastCubes = cubes;
        return cubes;
    }
}
