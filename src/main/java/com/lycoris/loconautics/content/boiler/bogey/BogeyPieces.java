package com.lycoris.loconautics.content.boiler.bogey;

import com.lycoris.loconautics.foundation.ColorOrder;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;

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
    }

    private BogeyPieces() {
    }

    private static List<String> colors() {
        List<String> out = new ArrayList<>();
        for (DyeColor dye : ColorOrder.ORDER) out.add(dye.getSerializedName());
        out.addAll(ColorOrder.EXTRA);
        return List.copyOf(out);
    }

    public static Item item(BogeyPiece piece, String color) {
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
