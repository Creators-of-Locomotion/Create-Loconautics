package com.lycoris.loconautics.client.creativetab;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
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

    private static volatile Map<ResourceLocation, List<Group>> folds = Map.of();

    public record Group(TagKey<Item> tag, List<TagKey<Item>> subs) {
    }

    public CreativeFoldLoader() {
        super(GSON, DIRECTORY);
    }

    public static List<Group> foldsFor(ResourceLocation tab) {
        return folds.getOrDefault(tab, List.of());
    }

    public static List<Group> allFolds() {
        List<Group> all = new ArrayList<>();
        for (List<Group> groups : folds.values()) {
            for (Group group : groups) {
                if (all.stream().noneMatch(g -> g.tag().equals(group.tag()))) {
                    all.add(group);
                }
            }
        }
        return all;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, List<Group>> byTab = new LinkedHashMap<>();
        for (var entry : files.entrySet()) {
            try {
                JsonObject root = GsonHelper.convertToJsonObject(entry.getValue(), "root");
                ResourceLocation tab = ResourceLocation.parse(GsonHelper.getAsString(root, "tab"));
                List<Group> groups = new ArrayList<>();
                for (JsonElement element : GsonHelper.getAsJsonArray(root, "tags")) {
                    groups.add(group(element));
                }
                List<Group> merged = byTab.computeIfAbsent(tab, k -> new ArrayList<>());
                for (Group group : groups) {
                    if (merged.stream().noneMatch(g -> g.tag().equals(group.tag()))) {
                        merged.add(group);
                    }
                }
            } catch (JsonParseException | ResourceLocationException e) {
                LoconauticsConstants.LOGGER.warn("[creativefold] bad file {}: {}", entry.getKey(), e.getMessage());
            }
        }
        folds = Map.copyOf(byTab);
    }

    // a tag id, or an object whose subs open as folds of their own
    private static Group group(JsonElement element) {
        if (!element.isJsonObject()) {
            return new Group(tag(GsonHelper.convertToString(element, "tags")), List.of());
        }
        JsonObject object = element.getAsJsonObject();
        List<TagKey<Item>> subs = new ArrayList<>();
        for (JsonElement sub : GsonHelper.getAsJsonArray(object, "subs", new JsonArray())) {
            subs.add(tag(GsonHelper.convertToString(sub, "subs")));
        }
        return new Group(tag(GsonHelper.getAsString(object, "tag")), subs);
    }

    private static TagKey<Item> tag(String id) {
        return TagKey.create(Registries.ITEM, ResourceLocation.parse(id));
    }
}
