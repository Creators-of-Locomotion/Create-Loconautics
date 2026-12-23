package com.lycoris.loconautics.mixin;

import com.google.common.collect.Table;
import com.lycoris.loconautics.compat.Mods;
import com.lycoris.loconautics.foundation.state.CompactNeighborTable;
import it.unimi.dsi.fastutil.objects.Reference2ObjectArrayMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.loading.FMLLoader;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = StateHolder.class, remap = false)
public abstract class StateHolderNeighborMixin<O, S> {
    @Shadow @Final protected O owner;
    @Shadow @Final private Reference2ObjectArrayMap<Property<?>, Comparable<?>> values;
    @Shadow private Table<Property<?>, Comparable<?>, S> neighbours;

    @Inject(method = "populateNeighbours", at = @At("HEAD"), cancellable = true)
    private void loconautics$compactNeighbors(Map<Map<Property<?>, Comparable<?>>, S> possibleStateMap, CallbackInfo ci) {
        if (neighbours != null || values.isEmpty() || !(owner instanceof Block)) return;
        if (!owner.getClass().getName().startsWith("com.lycoris.loconautics.") || Mods.FERRITECORE.isLoaded()) return;
        S first = possibleStateMap.values().iterator().next();
        neighbours = CompactNeighborTable.of(possibleStateMap, values, ((StateHolderNeighborMixin<?, ?>) first).neighbours);
        if (!FMLLoader.isProduction()) loconautics$checkAgainstVanilla(possibleStateMap);
        ci.cancel();
    }

    private void loconautics$checkAgainstVanilla(Map<Map<Property<?>, Comparable<?>>, S> possibleStateMap) {
        for (Entry<Property<?>, Comparable<?>> entry : values.entrySet()) {
            for (Comparable<?> value : entry.getKey().getPossibleValues()) {
                Map<Property<?>, Comparable<?>> neighborValues = new Reference2ObjectArrayMap<>(values);
                neighborValues.put(entry.getKey(), value);
                S expected = value.equals(entry.getValue()) ? null : possibleStateMap.get(neighborValues);
                if (neighbours.get(entry.getKey(), value) != expected) {
                    throw new IllegalStateException("Compact neighbor table differs from vanilla on " + owner
                            + " " + entry.getKey().getName() + "=" + value);
                }
            }
        }
    }
}
