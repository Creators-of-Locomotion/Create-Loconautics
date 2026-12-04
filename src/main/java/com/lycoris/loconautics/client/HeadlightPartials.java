package com.lycoris.loconautics.client;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.headlight.HeadlightType;
import com.lycoris.loconautics.foundation.ColorOrder;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.world.item.DyeColor;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class HeadlightPartials {
    private HeadlightPartials() {}

    private static final Map<HeadlightType, Map<DyeColor, PartialModel>> BODIES = new EnumMap<>(HeadlightType.class);

    private static final Map<HeadlightType, PartialModel> LENSES = new EnumMap<>(HeadlightType.class);

    static {
        for (HeadlightType type : HeadlightType.values()) {
            String name = type.getSerializedName();
            Map<DyeColor, PartialModel> bodies = new LinkedHashMap<>();
            for (DyeColor color : ColorOrder.ORDER) {
                bodies.put(color, PartialModel.of(
                        LoconauticsConstants.id("block/headlight/" + color.getSerializedName() + "/" + name)));
            }
            BODIES.put(type, bodies);
            LENSES.put(type, PartialModel.of(LoconauticsConstants.id("block/headlight/lens/" + name)));
        }
    }

    public static PartialModel body(HeadlightType type, DyeColor color) {
        return BODIES.get(type).get(color);
    }

    public static PartialModel lens(HeadlightType type) {
        return LENSES.get(type);
    }

    public static void init() {}
}
