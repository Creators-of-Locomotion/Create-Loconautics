package com.lycoris.loconautics.content.headlight;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class HeadlightTracker {
    private static final Set<HeadlightBlockEntity> LOADED = ConcurrentHashMap.newKeySet();

    private HeadlightTracker() {
    }

    public static void add(HeadlightBlockEntity light) {
        LOADED.add(light);
    }

    public static void remove(HeadlightBlockEntity light) {
        LOADED.remove(light);
    }

    public static Iterable<HeadlightBlockEntity> all() {
        return LOADED;
    }

    public static void clear() {
        LOADED.clear();
    }
}
