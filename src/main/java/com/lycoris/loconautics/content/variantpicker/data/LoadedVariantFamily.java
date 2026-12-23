package com.lycoris.loconautics.content.variantpicker.data;

import com.google.gson.JsonObject;
import com.lycoris.loconautics.content.variantpicker.BlockVariantRegistry;
import com.lycoris.loconautics.foundation.ColorOrder;
import io.netty.handler.codec.DecoderException;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record LoadedVariantFamily(List<Type> types) {
    public static final int MAX_FAMILIES = 512;

    public static final int MAX_ENTRIES = 512;

    public record Type(String name, Map<Integer, ResourceLocation> colors, List<String> materials,
                       Map<Integer, Map<Integer, ResourceLocation>> wrapped, String state) {
    }

    public static int colorIndex(String name) {
        if (name.equals("colorless")) return BlockVariantRegistry.COLORLESS_INDEX;
        int extra = ColorOrder.extraIndex(name);
        if (extra >= 0) return extra;
        DyeColor dye = DyeColor.byName(name, null);
        return dye == null ? -1 : ColorOrder.indexOf(dye);
    }


    public static LoadedVariantFamily fromJson(JsonObject root) {
        List<Type> types = new ArrayList<>();
        if (root.has("blocks")) {
            for (var el : root.getAsJsonArray("blocks")) {
                ResourceLocation id = ResourceLocation.parse(el.getAsString());
                Map<Integer, ResourceLocation> colors = new LinkedHashMap<>();
                colors.put(BlockVariantRegistry.COLORLESS_INDEX, id);
                types.add(new Type(id.toString(), colors, List.of(), Map.of(), ""));
            }
        }
        if (!root.has("types")) {
            checkSizes(types);
            return new LoadedVariantFamily(types);
        }
        for (var el : root.getAsJsonArray("types")) {
            JsonObject t = el.getAsJsonObject();
            String name = t.get("name").getAsString();

            Map<Integer, ResourceLocation> colors = new LinkedHashMap<>();
            if (t.has("block")) {
                colors.put(BlockVariantRegistry.COLORLESS_INDEX, ResourceLocation.parse(t.get("block").getAsString()));
            }
            if (t.has("colors")) {
                for (var e : t.getAsJsonObject("colors").entrySet()) {
                    int ci = colorIndex(e.getKey());
                    if (ci >= 0) colors.put(ci, ResourceLocation.parse(e.getValue().getAsString()));
                }
            }

            List<String> materials = new ArrayList<>();
            if (t.has("materials")) {
                for (var m : t.getAsJsonArray("materials")) materials.add(m.getAsString());
            }

            Map<Integer, Map<Integer, ResourceLocation>> wrapped = new LinkedHashMap<>();
            if (t.has("wrapped") && !materials.isEmpty()) {
                for (var ce : t.getAsJsonObject("wrapped").entrySet()) {
                    int ci = colorIndex(ce.getKey());
                    if (ci < 0) continue;
                    Map<Integer, ResourceLocation> row = new LinkedHashMap<>();
                    for (var me : ce.getValue().getAsJsonObject().entrySet()) {
                        int mi = materials.indexOf(me.getKey());
                        if (mi >= 0) row.put(mi, ResourceLocation.parse(me.getValue().getAsString()));
                    }
                    if (!row.isEmpty()) wrapped.put(ci, row);
                }
            }
            String state = t.has("state") ? t.get("state").getAsString() : "";
            types.add(new Type(name, colors, materials, wrapped, state));
        }
        checkSizes(types);
        return new LoadedVariantFamily(types);
    }

    private static void checkSizes(List<Type> types) {
        boolean tooBig = types.size() > MAX_ENTRIES;
        for (Type type : types) {
            tooBig |= type.colors.size() > MAX_ENTRIES || type.materials.size() > MAX_ENTRIES
                    || type.wrapped.size() > MAX_ENTRIES
                    || type.wrapped.values().stream().anyMatch(row -> row.size() > MAX_ENTRIES);
        }
        if (tooBig) throw new IllegalArgumentException("variant family has more than " + MAX_ENTRIES + " entries");
    }

    public static void write(FriendlyByteBuf buf, List<LoadedVariantFamily> families) {
        buf.writeVarInt(families.size());
        for (LoadedVariantFamily fam : families) {
            buf.writeVarInt(fam.types.size());
            for (Type type : fam.types) {
                buf.writeUtf(type.name);
                buf.writeVarInt(type.colors.size());
                for (var e : type.colors.entrySet()) {
                    buf.writeVarInt(e.getKey());
                    buf.writeResourceLocation(e.getValue());
                }
                buf.writeUtf(type.state);
                buf.writeVarInt(type.materials.size());
                for (String m : type.materials) buf.writeUtf(m);
                buf.writeVarInt(type.wrapped.size());
                for (var ce : type.wrapped.entrySet()) {
                    buf.writeVarInt(ce.getKey());
                    buf.writeVarInt(ce.getValue().size());
                    for (var me : ce.getValue().entrySet()) {
                        buf.writeVarInt(me.getKey());
                        buf.writeResourceLocation(me.getValue());
                    }
                }
            }
        }
    }

    private static int bounded(FriendlyByteBuf buf, int max) {
        int n = buf.readVarInt();
        if (n < 0 || n > max) throw new DecoderException("variant entry count " + n);
        return n;
    }

    public static List<LoadedVariantFamily> read(FriendlyByteBuf buf) {
        int fc = bounded(buf, MAX_FAMILIES);
        List<LoadedVariantFamily> families = new ArrayList<>(fc);
        for (int f = 0; f < fc; f++) {
            int tc = bounded(buf, MAX_ENTRIES);
            List<Type> types = new ArrayList<>(tc);
            for (int t = 0; t < tc; t++) {
                String name = buf.readUtf();
                int cc = bounded(buf, MAX_ENTRIES);
                Map<Integer, ResourceLocation> colors = new LinkedHashMap<>();
                for (int c = 0; c < cc; c++) colors.put(buf.readVarInt(), buf.readResourceLocation());
                String state = buf.readUtf();
                int mc = bounded(buf, MAX_ENTRIES);
                List<String> materials = new ArrayList<>(mc);
                for (int m = 0; m < mc; m++) materials.add(buf.readUtf());
                int wc = bounded(buf, MAX_ENTRIES);
                Map<Integer, Map<Integer, ResourceLocation>> wrapped = new LinkedHashMap<>();
                for (int w = 0; w < wc; w++) {
                    int ci = buf.readVarInt();
                    int rc = bounded(buf, MAX_ENTRIES);
                    Map<Integer, ResourceLocation> row = new LinkedHashMap<>();
                    for (int r = 0; r < rc; r++) row.put(buf.readVarInt(), buf.readResourceLocation());
                    wrapped.put(ci, row);
                }
                types.add(new Type(name, colors, materials, wrapped, state));
            }
            families.add(new LoadedVariantFamily(types));
        }
        return families;
    }
}
