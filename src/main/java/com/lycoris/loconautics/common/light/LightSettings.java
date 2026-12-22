package com.lycoris.loconautics.common.light;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

public record LightSettings(
        boolean on,
        int rgb,
        float range,
        float angleDeg,
        float nearRadius,
        float intensity,
        float density,
        float falloff) {
    public static final int AUTO_RGB = -1;
    public static final int DEFAULT_RGB = 0xFFD98A;
    public static final float MAX_RANGE = 64.0f;
    public static final float MIN_RANGE = 0.5f;
    public static final float MAX_ANGLE_DEG = 60.0f;
    public static final float MIN_ANGLE_DEG = 2.0f;
    public static final float MAX_NEAR_RADIUS = 2.0f;
    public static final float MAX_INTENSITY = 4.0f;
    public static final float MAX_DENSITY = 4.0f;
    public static final float MIN_FALLOFF = 0.2f;
    public static final float MAX_FALLOFF = 4.0f;

    public static final LightSettings DEFAULT =
            new LightSettings(true, AUTO_RGB, 48.0f, 14.0f, 0.25f, 1.0f, 1.0f, 1.0f);

    public LightSettings {
        rgb = rgb < 0 ? AUTO_RGB : rgb & 0xFFFFFF;
        range = clean(range, MIN_RANGE, MAX_RANGE);
        angleDeg = clean(angleDeg, MIN_ANGLE_DEG, MAX_ANGLE_DEG);
        nearRadius = clean(nearRadius, 0.0f, MAX_NEAR_RADIUS);
        intensity = clean(intensity, 0.0f, MAX_INTENSITY);
        density = clean(density, 0.0f, MAX_DENSITY);
        falloff = clean(falloff, MIN_FALLOFF, MAX_FALLOFF);
    }

    private static float clean(float value, float min, float max) {
        return Float.isNaN(value) ? min : Mth.clamp(value, min, max);
    }

    public static int parseHex(String text, int fallback) {
        String s = text.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.length() == 3) {
            s = String.valueOf(s.charAt(0)) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        }
        if (s.length() != 6) {
            return fallback;
        }
        try {
            return Integer.parseInt(s, 16);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static String toHex(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }

    public boolean isAuto() {
        return rgb < 0;
    }

    public float angleRad() {
        return (float) Math.toRadians(angleDeg);
    }

    public LightSettings withOn(boolean value) {
        return new LightSettings(value, rgb, range, angleDeg, nearRadius, intensity, density, falloff);
    }

    public LightSettings withRgb(int value) {
        return new LightSettings(on, value, range, angleDeg, nearRadius, intensity, density, falloff);
    }

    public LightSettings withRange(float value) {
        return new LightSettings(on, rgb, value, angleDeg, nearRadius, intensity, density, falloff);
    }

    public LightSettings withAngleDeg(float value) {
        return new LightSettings(on, rgb, range, value, nearRadius, intensity, density, falloff);
    }

    public LightSettings withNearRadius(float value) {
        return new LightSettings(on, rgb, range, angleDeg, value, intensity, density, falloff);
    }

    public LightSettings withIntensity(float value) {
        return new LightSettings(on, rgb, range, angleDeg, nearRadius, value, density, falloff);
    }

    public LightSettings withDensity(float value) {
        return new LightSettings(on, rgb, range, angleDeg, nearRadius, intensity, value, falloff);
    }

    public LightSettings withFalloff(float value) {
        return new LightSettings(on, rgb, range, angleDeg, nearRadius, intensity, density, value);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("On", on);
        tag.putInt("Rgb", rgb);
        tag.putFloat("Range", range);
        tag.putFloat("Angle", angleDeg);
        tag.putFloat("NearRadius", nearRadius);
        tag.putFloat("Intensity", intensity);
        tag.putFloat("Density", density);
        tag.putFloat("Falloff", falloff);
        return tag;
    }

    public static LightSettings load(CompoundTag tag) {
        if (!tag.contains("Rgb")) {
            return DEFAULT;
        }
        return new LightSettings(
                tag.getBoolean("On"),
                tag.getInt("Rgb"),
                tag.getFloat("Range"),
                tag.getFloat("Angle"),
                tag.getFloat("NearRadius"),
                tag.getFloat("Intensity"),
                tag.getFloat("Density"),
                tag.getFloat("Falloff"));
    }
}
