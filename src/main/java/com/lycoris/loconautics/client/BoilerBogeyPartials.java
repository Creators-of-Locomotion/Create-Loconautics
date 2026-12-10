package com.lycoris.loconautics.client;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.client.boilerbogey.BoilerBogeyGearData;
import com.lycoris.loconautics.client.boilerbogey.BoilerBogeyGearVariant;
import com.lycoris.loconautics.compat.Mods;
import com.lycoris.loconautics.common.track.Gauge;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;

// client only, own models, not shared with other bogey styles
@OnlyIn(Dist.CLIENT)
public final class BoilerBogeyPartials {

    private static final Map<String, PartialModel> BY_NAME = new HashMap<>();
    // indexed by gauge, then wheel pair count, then by model
    public static final PartialModel[][][] GEAR_PART = new PartialModel[Gauge.values().length][][];
    public static final PartialModel[][][] GEAR_STATIC = new PartialModel[Gauge.values().length][][];

    static {
        for (Gauge gauge : Gauge.values()) {
            if (gauge != Gauge.STANDARD && !Mods.RAILWAYS.isLoaded()) continue;
            GEAR_PART[gauge.ordinal()] = new PartialModel[BoilerBogeyGearData.BY_PAIRS.length][];
            GEAR_STATIC[gauge.ordinal()] = new PartialModel[BoilerBogeyGearData.BY_PAIRS.length][];
            for (int pairs = 0; pairs < BoilerBogeyGearData.BY_PAIRS.length; pairs++) {
                BoilerBogeyGearVariant gear = BoilerBogeyGearData.BY_PAIRS[pairs];
                GEAR_PART[gauge.ordinal()][pairs] = gear(gauge, gear.part);
                GEAR_STATIC[gauge.ordinal()][pairs] = gear(gauge, gear.staticPart);
            }
        }
    }

    private static final float WHEEL_INNER = 12f;

    private BoilerBogeyPartials() {
    }

    private static PartialModel[] gear(Gauge gauge, String[] names) {
        PartialModel[] out = new PartialModel[names.length];
        for (int i = 0; i < names.length; i++) {
            String folder = redrawn(names[i]) ? gauge.modelFolder() : "";
            out[i] = BY_NAME.computeIfAbsent(folder + names[i],
                    path -> PartialModel.of(LoconauticsConstants.id("block/boiler/bogey/gear/parts/industrial/" + path)));
        }
        return out;
    }

    public static boolean redrawn(String model) {
        return model.equals("wheels") || model.startsWith("bogey_chassis") || model.equals("piston_frame_support");
    }

    public static float lateral(Gauge gauge, String model, float center) {
        if (redrawn(model) || Math.abs(center) <= WHEEL_INNER) return center;
        return center + Math.signum(center) * gauge.shiftPixels();
    }

    public static void init() {
    }
}
