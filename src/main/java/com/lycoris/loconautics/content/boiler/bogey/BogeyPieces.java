package com.lycoris.loconautics.content.boiler.bogey;

import com.lycoris.loconautics.foundation.ColorOrder;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BogeyPieces {
    public static final String BASE_COLOR = "industrial";
    public static final List<String> COLORS = colors();

    private static final Map<BogeyPiece, Map<String, DeferredHolder<Item, BogeyPieceItem>>> ITEMS = new LinkedHashMap<>();

    static {
        for (BogeyPiece piece : BogeyPiece.values()) {
            Map<String, DeferredHolder<Item, BogeyPieceItem>> byColor = new LinkedHashMap<>();
            for (String color : COLORS) {
                byColor.put(color, LoconauticsRegistries.ITEMS.register(color + "_" + piece.id(),
                        () -> new BogeyPieceItem(piece, color)));
            }
            ITEMS.put(piece, byColor);
        }
        Map<String, DeferredHolder<Item, BogeyPieceItem>> wheels = new LinkedHashMap<>();
        for (String color : COLORS) {
            if (color.equals(BASE_COLOR)) continue;
            wheels.put(color, LoconauticsRegistries.ITEMS.register(color + "_train_wheel",
                    () -> new BogeyPieceItem(null, color)));
        }
        ITEMS.put(null, wheels);
    }

    private BogeyPieces() {
    }

    private static List<String> colors() {
        List<String> out = new ArrayList<>();
        for (DyeColor dye : ColorOrder.ORDER) out.add(dye.getSerializedName());
        out.addAll(ColorOrder.EXTRA);
        return List.copyOf(out);
    }

    // the industrial wheel keeps its old id
    public static Item item(@Nullable BogeyPiece piece, String color) {
        if (piece == null && color.equals(BASE_COLOR)) return LoconauticsRegistries.TRAIN_WHEEL.get();
        return ITEMS.get(piece).get(color).get();
    }

    public static List<BogeyPieceItem> all() {
        List<BogeyPieceItem> out = new ArrayList<>();
        ITEMS.values().forEach(m -> m.values().forEach(h -> out.add(h.get())));
        return out;
    }

    public static void init() {
    }
}
