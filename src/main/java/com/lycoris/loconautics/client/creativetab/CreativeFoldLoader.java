package com.lycoris.loconautics.client.creativetab;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.lycoris.loconautics.LoconauticsConstants;
import net.minecraft.ResourceLocationException;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CreativeFoldLoader extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new Gson();
    private static final String DIRECTORY = "creative_fold_groups";

    private static volatile Map<ResourceLocation, List<TagKey<Item>>> folds = Map.of();

    public CreativeFoldLoader() {
        super(GSON, DIRECTORY);
    }

    public static List<TagKey<Item>> foldsFor(ResourceLocation tab) {
        return folds.getOrDefault(tab, List.of());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, List<TagKey<Item>>> byTab = new LinkedHashMap<>();
        for (var entry : files.entrySet()) {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(entry.getValue(), "root");
                ResourceLocation tab = ResourceLocation.parse(GsonHelper.getAsString(root, "tab"));
                List<TagKey<Item>> tags = new ArrayList<>();
                for (JsonElement element : GsonHelper.getAsJsonArray(root, "tags")) {
                    tags.add(TagKey.create(Registries.ITEM, ResourceLocation.parse(GsonHelper.convertToString(element, "tags"))));
                }
                List<TagKey<Item>> merged = byTab.computeIfAbsent(tab, k -> new ArrayList<>());
                for (TagKey<Item> tag : tags) {
                    if (!merged.contains(tag)) {
                        merged.add(tag);
                    }
                }
            } catch (JsonParseException | ResourceLocationException e) {
                LoconauticsConstants.LOGGER.warn("[creativefold] bad file {}: {}", entry.getKey(), e.getMessage());
            }
        }
        folds = Map.copyOf(byTab);
    }
}
