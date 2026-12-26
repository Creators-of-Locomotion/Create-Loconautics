package com.lycoris.loconautics.content.boiler;

public final class BoilerBurn {
    private static final int DEFAULT_FUEL_TICKS = 1600;
    private static final double BOILING_C = 100.0;
    private static final float COLD_FIRE_EFFICIENCY = 0.15f;
    private static final float LOW_WATER_HEAT_SHARE = 0.25f;

    public record Warmth(BoilerState state, int ticks) {
    }

    private BoilerBurn() {
    }

    public static float rate(float poolUsedFraction, float burnMultiplier, float masterFraction, float rateScale) {
        return (1f + poolUsedFraction) * burnMultiplier * masterFraction * rateScale;
    }

    public static int fuelTicks(int burnTime) {
        return burnTime <= 0 ? DEFAULT_FUEL_TICKS : burnTime;
    }

    public static int fuelSeconds(float burning, float queued, float rate) {
        float ticks = (burning + queued) / rate;
        return Math.round(ticks / 20f);
    }

    public static float temperatureFraction(int warmupTicks, int warmupTarget) {
        return warmupTarget <= 0 ? 0f : warmupTicks / (float) warmupTarget;
    }

    public static float warmthEfficiency(double ambient, double working, float temperatureFraction) {
        float boiling = boilingFraction(ambient, working);
        if (temperatureFraction < boiling) return 0f;
        if (boiling >= 1f) return 1f;
        float span = Math.min(1f, (temperatureFraction - boiling) / (1f - boiling));
        return COLD_FIRE_EFFICIENCY + (1f - COLD_FIRE_EFFICIENCY) * span;
    }

    public static float steamTemperature(double ambient, double working, float temperatureFraction, float lowWater,
            float jitter) {
        double curve = Math.sqrt(Math.max(0f, temperatureFraction));
        double lowWaterHeat = 1.0 + LOW_WATER_HEAT_SHARE * lowWater;
        return (float) (ambient + (working - ambient) * curve * lowWaterHeat) + jitter;
    }

    public static int coolWarmup(int warmupTicks, float awayTicks) {
        return Math.max(0, warmupTicks - Math.round(awayTicks));
    }

    public static Warmth warm(BoilerState state, int warmupTicks, int warmupTarget, boolean burning,
            boolean watered) {
        boolean fed = burning && watered;
        return switch (state) {
            case COLD -> new Warmth(fed ? BoilerState.WARMING : state, warmupTicks);
            case WARMING -> {
                if (fed) {
                    int ticks = Math.min(warmupTarget, warmupTicks + 1);
                    yield new Warmth(ticks >= warmupTarget ? BoilerState.HOT : state, ticks);
                }
                yield burning || watered ? new Warmth(BoilerState.STARVED, warmupTicks) : cooled(state, warmupTicks);
            }
            case HOT -> new Warmth(fed ? state : BoilerState.STARVED, warmupTicks);
            case STARVED -> {
                if (fed) yield new Warmth(BoilerState.WARMING, warmupTicks);
                if (burning) yield new Warmth(state, Math.min(warmupTarget, warmupTicks + 1));
                yield cooled(state, warmupTicks);
            }
        };
    }

    private static Warmth cooled(BoilerState state, int warmupTicks) {
        int ticks = Math.max(0, warmupTicks - 1);
        return new Warmth(ticks == 0 ? BoilerState.COLD : state, ticks);
    }

    private static float boilingFraction(double ambient, double working) {
        if (working <= BOILING_C) return 0f;
        double ratio = Math.max(0.0, (BOILING_C - ambient) / (working - ambient));
        return (float) (ratio * ratio);
    }
}
