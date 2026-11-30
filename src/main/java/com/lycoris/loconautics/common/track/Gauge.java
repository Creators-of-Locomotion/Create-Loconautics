package com.lycoris.loconautics.common.track;

import com.simibubi.create.content.trains.track.TrackMaterial;
import net.minecraft.resources.ResourceLocation;

public enum Gauge {
    STANDARD(0.0),
    NARROW(-0.4375),
    WIDE(0.5);

    public static final double STANDARD_HALF = 0.965;

    private static final ResourceLocation NARROW_TYPE = ResourceLocation.fromNamespaceAndPath("railways", "narrow_gauge");
    private static final ResourceLocation WIDE_TYPE = ResourceLocation.fromNamespaceAndPath("railways", "wide_gauge");
    private static final ResourceLocation UNIVERSAL_TYPE = ResourceLocation.fromNamespaceAndPath("railways", "universal");

    public final double offset;

    Gauge(double offset) {
        this.offset = offset;
    }

    public double halfGauge() {
        return STANDARD_HALF + offset;
    }

    public float shiftPixels() {
        return (float) (offset * 16);
    }

    public String modelFolder() {
        return this == STANDARD ? "" : name().toLowerCase() + "/";
    }

    public static Gauge of(TrackMaterial.TrackType type) {
        if (type == null) return STANDARD;
        if (WIDE_TYPE.equals(type.id)) return WIDE;
        if (NARROW_TYPE.equals(type.id) || UNIVERSAL_TYPE.equals(type.id)) return NARROW;
        return STANDARD;
    }
}
