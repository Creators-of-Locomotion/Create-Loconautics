package com.lycoris.loconautics.content.boiler;

public final class BoilerPressure {
    private static final float VENT_PER_TICK = 0.004f;
    private static final float IDLE_BLEED_PER_TICK = 0.002f;
    private static final float WHISTLE_MIN = 0.3f;
    private static final float POOL_DRAW_MULTIPLIER = 2.5f;
    private static final float BOGEY_TARGET = 0.7f;
    private static final float BOGEY_TRIM_PER_TICK = 0.0008f;
    private static final float BOGEY_TRIM_EASE = 0.05f;
    private static final float COAST_RISE_MULTIPLIER = 2f;
    private static final float LOW_WATER_RISE_BOOST = 1.0f;

    private BoilerPressure() {
    }

    public static float burstShare(float pressure, float burst) {
        return burst <= 0f ? 0f : pressure / burst;
    }

    public static float fraction(float pressure, float burst) {
        return burst <= 0f ? 1f : Math.min(1f, pressure / burst);
    }

    public static float drive(float pressure, float temperatureCap) {
        return Math.min(Math.min(1f, pressure), temperatureCap);
    }

    public static boolean canWhistle(float fraction) {
        return fraction >= WHISTLE_MIN;
    }

    public static float whistleStrength(float fraction) {
        return Math.min(1f, (fraction - WHISTLE_MIN) / (1f - WHISTLE_MIN));
    }

    public static float rise(float risePerTick, float temperatureCap, float draftChoke, float warmthEfficiency,
            float masterFraction, float lowWater) {
        return risePerTick * temperatureCap * draftChoke * warmthEfficiency * masterFraction
                * (1f + LOW_WATER_RISE_BOOST * lowWater);
    }

    public static float coastRise(float risePerTick, float pressure, float warmth, boolean watered) {
        if (!watered || pressure >= warmth) return 0f;
        return risePerTick * COAST_RISE_MULTIPLIER * warmth;
    }

    public static float vent(float valveOpening) {
        return VENT_PER_TICK * valveOpening;
    }

    public static float idleBleed(boolean canLose) {
        return canLose ? IDLE_BLEED_PER_TICK : 0f;
    }

    public static float coolingBleed(float idleBleed, float warmth) {
        return idleBleed * (1f - warmth);
    }

    public static float poolDraw(float risePerTick, float usedFraction) {
        return risePerTick * usedFraction * POOL_DRAW_MULTIPLIER;
    }

    public static float bogeyTrim(float pressure, float burst) {
        float excess = pressure - BOGEY_TARGET * burst;
        return Math.max(0f, Math.min(excess * BOGEY_TRIM_EASE, BOGEY_TRIM_PER_TICK));
    }

    public static float vented(float pressure, float rise, float vent) {
        return Math.min(vent, pressure + rise);
    }

    public static float next(float pressure, float rise, float vent, float bleed, float draw) {
        return Math.max(0f, pressure + rise - vent - bleed - draw);
    }

    public static float ventedFraction(float vented, float risePerTick) {
        float full = risePerTick * POOL_DRAW_MULTIPLIER;
        return full <= 0f ? 0f : Math.min(1f, vented / full);
    }

    public static float bledOff(float pressure, float bleed) {
        return Math.max(0f, pressure - bleed);
    }

    public static float cooled(float pressure, float warmth) {
        return Math.min(pressure, warmth);
    }
}
