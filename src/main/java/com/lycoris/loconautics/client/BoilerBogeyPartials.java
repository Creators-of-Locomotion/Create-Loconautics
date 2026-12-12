package com.lycoris.loconautics.client;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.client.boilerbogey.BoilerBogeyGear;
import com.lycoris.loconautics.client.boilerbogey.BoilerBogeyGearData;
import com.lycoris.loconautics.client.boilerbogey.BoilerBogeyGearVariant;
import com.lycoris.loconautics.compat.Mods;
import com.lycoris.loconautics.common.track.Gauge;
import com.lycoris.loconautics.content.boiler.bogey.BogeyPiece;
import com.lycoris.loconautics.content.boiler.bogey.BogeyPieces;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;

// client only, own models, not shared with other bogey styles
@OnlyIn(Dist.CLIENT)
public final class BoilerBogeyPartials {

    private static final Map<String, PartialModel> BY_NAME = new HashMap<>();

    static {
        for (Gauge gauge : Gauge.values()) {
            if (gauge != Gauge.STANDARD && !Mods.RAILWAYS.isLoaded()) continue;
            register(gauge, "wheels");
            register(gauge, BoilerBogeyGear.TAIL);
            for (BoilerBogeyGearVariant gear : BoilerBogeyGearData.BY_PAIRS) {
                for (String name : gear.part) register(gauge, name);
                for (String name : gear.staticPart) register(gauge, name);
            }
        }
    }

    private static final float WHEEL_INNER = 12f;

    private BoilerBogeyPartials() {
    }

    private static void register(Gauge gauge, String model) {
        String folder = redrawn(model) ? gauge.modelFolder() : "";
        if (!painted(model)) {
            BY_NAME.computeIfAbsent(folder + model,
                    path -> PartialModel.of(LoconauticsConstants.id("block/boiler/bogey/gear/" + path)));
            return;
        }
        for (String color : BogeyPieces.COLORS) {
            BY_NAME.computeIfAbsent(color + "/" + folder + model, key -> PartialModel.of(
                    LoconauticsConstants.id("block/boiler/bogey/gear/parts/" + key)));
        }
    }

    public static PartialModel part(Gauge gauge, String model, String color) {
        String folder = redrawn(model) ? gauge.modelFolder() : "";
        if (!painted(model)) return BY_NAME.get(folder + model);
        return BY_NAME.get(color + "/" + folder + model);
    }

    private static boolean painted(String model) {
        return model.equals(BogeyPiece.WHEELS) || BogeyPiece.of(model) != null;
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
