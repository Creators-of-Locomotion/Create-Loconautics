package com.lycoris.loconautics.content.boiler;

public final class BoilerWater {
    private static final float PER_BODY_PER_TICK = 2.0f;
    private static final float RECYCLE_FRACTION = 0.65f;
    private static final float JITTER_MB = 120.0f;

    private BoilerWater() {
    }

    public static float low(int amount, int capacity) {
        if (capacity <= 0) return 0f;
        return 1f - Math.min(1f, Math.max(0, amount) / (float) capacity);
    }

    public static int wanted(float boilerCapacity, float steamLeaving) {
        return Math.round(boilerCapacity * PER_BODY_PER_TICK * steamLeaving);
    }

    public static int recycled(int drawn) {
        return (int) (drawn * RECYCLE_FRACTION);
    }

    public static float net(float boilerCapacity, float steamLeaving) {
        return boilerCapacity * PER_BODY_PER_TICK * steamLeaving * (1f - RECYCLE_FRACTION);
    }

    public static int secondsLeft(int amount, float net) {
        if (net <= 0f) return -1;
        return Math.round(amount / net / 20f);
    }

    public static float jitter(float triangular, float temperatureFraction) {
        return triangular * JITTER_MB * temperatureFraction;
    }

    public static int shown(int water, float jitter, int capacity) {
        return Math.max(0, Math.min(capacity, Math.round(water + jitter)));
    }

    public static int levels(int maxLevel, int water, int capacity) {
        return capacity <= 0 ? 0 : Math.round((float) maxLevel * water / capacity);
    }

    public static int share(int water, int capacity, int totalCapacity) {
        return totalCapacity <= 0 ? 0 : (int) ((long) water * capacity / totalCapacity);
    }
}
