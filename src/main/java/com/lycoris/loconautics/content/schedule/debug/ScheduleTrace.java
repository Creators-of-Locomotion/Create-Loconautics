package com.lycoris.loconautics.content.schedule.debug;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.config.DiagnosticsConfig;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.lycoris.loconautics.foundation.LogFormat.shortId;

public final class ScheduleTrace {
    private static final int RING = 64;
    private static final Map<UUID, ArrayDeque<String>> RINGS = new HashMap<>();
    private static final Map<UUID, String> LAST_STEP = new HashMap<>();
    private static UUID focus;

    private ScheduleTrace() {
    }

    public static boolean on(UUID trainId) {
        return DiagnosticsConfig.Channel.SCHEDULE.enabled() && (focus == null || focus.equals(trainId));
    }

    public static boolean recording() {
        return DiagnosticsConfig.debugOutput();
    }

    public static void event(UUID trainId, String line) {
        if (DiagnosticsConfig.debugOutput()) {
            ArrayDeque<String> ring = RINGS.computeIfAbsent(trainId, id -> new ArrayDeque<>());
            if (ring.size() >= RING) {
                ring.pollFirst();
            }
            ring.addLast(line);
        }
        if (on(trainId)) {
            LoconauticsConstants.TRACE.warn("[sched] {} {}", shortId(trainId), line);
        }
    }

    public static void step(UUID trainId, String key, String line) {
        if (!key.equals(LAST_STEP.put(trainId, key))) {
            event(trainId, line);
        }
    }

    public static void forget(UUID trainId) {
        RINGS.remove(trainId);
        LAST_STEP.remove(trainId);
    }

    public static List<String> dump(UUID trainId) {
        ArrayDeque<String> ring = RINGS.get(trainId);
        return ring == null ? new ArrayList<>() : new ArrayList<>(ring);
    }

    public static void setFocus(UUID trainId) {
        focus = trainId;
    }

    public static UUID focus() {
        return focus;
    }

    public static void clearAll() {
        RINGS.clear();
        LAST_STEP.clear();
    }
}
