package com.lycoris.loconautics.compat.railways;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.common.track.Gauge;
import com.lycoris.loconautics.content.boiler.bogey.BoilerBogeyStyles;
import com.simibubi.create.content.trains.bogey.BogeyStyle;
import com.simibubi.create.content.trains.track.TrackMaterial;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class RailwaysGauges {
    private static final String TRACK_TYPES = "com.railwayteam.railways.registry.CRTrackMaterials$CRTrackType";
    private static final String BOGEY_STYLES = "com.railwayteam.railways.registry.CRBogeyStyles";
    private static final Map<Gauge, TrackMaterial.TrackType> TYPES = new ConcurrentHashMap<>();

    private RailwaysGauges() {
    }

    public static TrackMaterial.TrackType trackType(Gauge gauge) {
        if (gauge == Gauge.STANDARD) {
            return TrackMaterial.TrackType.STANDARD;
        }
        return TYPES.computeIfAbsent(gauge, RailwaysGauges::lookup);
    }

    private static TrackMaterial.TrackType lookup(Gauge gauge) {
        String field = gauge == Gauge.NARROW ? "NARROW_GAUGE" : "WIDE_GAUGE";
        try {
            return (TrackMaterial.TrackType) Class.forName(TRACK_TYPES).getField(field).get(null);
        } catch (ReflectiveOperationException | LinkageError missing) {
            LoconauticsConstants.LOGGER.warn("Railways has no {} track type, the {} boiler bogey stays on standard track",
                    field, gauge);
            return TrackMaterial.TrackType.STANDARD;
        }
    }

    public static void mapStyles() {
        try {
            Method map = Class.forName(BOGEY_STYLES).getMethod("map", BogeyStyle.class,
                    TrackMaterial.TrackType.class, BogeyStyle.class, boolean.class);
            for (Gauge gauge : Gauge.values()) {
                if (gauge != Gauge.STANDARD) {
                    map.invoke(null, BoilerBogeyStyles.BOILER, trackType(gauge), BoilerBogeyStyles.styleOf(gauge), true);
                }
            }
        } catch (ReflectiveOperationException | LinkageError missing) {
            LoconauticsConstants.LOGGER.warn("Railways bogey styles could not be mapped, boiler bogeys keep the wrench only");
        }
    }
}
