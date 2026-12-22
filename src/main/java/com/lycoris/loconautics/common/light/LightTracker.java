package com.lycoris.loconautics.common.light;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class LightTracker<T extends BlockEntity> {
    private final Set<T> loaded = ConcurrentHashMap.newKeySet();

    public void add(T light) {
        loaded.add(light);
    }

    public void remove(T light) {
        loaded.remove(light);
    }

    public Iterable<T> all() {
        return loaded;
    }

    public Iterable<T> in(Level level) {
        loaded.removeIf(light -> light.isRemoved() || light.getLevel() != level);
        return loaded;
    }

    public void clear() {
        loaded.clear();
    }
}
