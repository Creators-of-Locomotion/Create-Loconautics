package com.lycoris.loconautics.compat.offroad;

import com.google.gson.JsonParser;
import com.lycoris.loconautics.content.boiler.bogey.BogeyPieces;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

// both sides, the wheel mount takes any item that carries the tire component
public final class OffroadTires {
    private static final ResourceLocation TIRE = ResourceLocation.fromNamespaceAndPath("offroad", "tire");
    private static final String TRAIN_WHEEL = "{\"radius\":0.875,\"rotation\":[0,0,0]}";

    private OffroadTires() {
    }

    public static void onDefaultComponents(ModifyDefaultComponentsEvent event) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(TIRE);
        if (type != null) fit(event, type);
    }

    private static <T> void fit(ModifyDefaultComponentsEvent event, DataComponentType<T> type) {
        T tire = type.codecOrThrow().parse(JsonOps.INSTANCE, JsonParser.parseString(TRAIN_WHEEL)).getOrThrow();
        for (String color : BogeyPieces.COLORS) {
            event.modify(BogeyPieces.item(null, color), builder -> builder.set(type, tire));
        }
    }
}
