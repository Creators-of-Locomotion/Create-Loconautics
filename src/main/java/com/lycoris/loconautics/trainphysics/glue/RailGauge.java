package com.lycoris.loconautics.trainphysics.glue;

import com.lycoris.loconautics.common.track.Gauge;
import com.simibubi.create.content.trains.track.TrackMaterial;
import net.minecraft.resources.ResourceLocation;

public final class RailGauge {

    private RailGauge() {
    }

    public static final double STANDARD_HALF = Gauge.STANDARD_HALF;

    private static final ResourceLocation PHANTOM = ResourceLocation.fromNamespaceAndPath("railways", "phantom");

    public static double halfGauge(TrackMaterial material) {
        if (material == null || PHANTOM.equals(material.id)) {
            return STANDARD_HALF;
        }
        return Gauge.of(material.trackType).halfGauge();
    }
}
