package com.lycoris.loconautics.client.creativetab;

import com.lycoris.loconautics.common.experimental.ExperimentalFeature;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CreativeFold {
    private static final Set<TagKey<Item>> OPEN = new HashSet<>();

    private final List<Object> template = new ArrayList<>();
    private final List<FoldSlot> groups = new ArrayList<>();
    private final Map<Integer, FoldSlot> dotByIndex = new LinkedHashMap<>();

    public record Built(List<ItemStack> shown, List<List<ItemStack>> covers) {
    }

    public CreativeFold(List<ItemStack> displayItems, List<TagKey<Item>> tags) {
        Set<TagKey<Item>> folded = new HashSet<>();
        for (ItemStack stack : displayItems) {
            if (stack.isEmpty()) {
                continue;
            }
            TagKey<Item> match = firstMatch(stack, tags);
            if (match == null) {
                template.add(stack);
                continue;
            }
            if (folded.contains(match)) {
                continue;
            }
            List<ItemStack> members = new ArrayList<>();
            for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(match)) {
                if (!ExperimentalFeature.disabled(holder.value())) {
                    members.add(new ItemStack(holder.value()));
                }
            }
            if (members.size() < 2) {
                template.add(stack);
                continue;
            }
            FoldSlot slot = new FoldSlot(match, stack, members);
            folded.add(match);
            template.add(slot);
            groups.add(slot);
        }
    }

    private static TagKey<Item> firstMatch(ItemStack stack, List<TagKey<Item>> tags) {
        for (TagKey<Item> tag : tags) {
            if (stack.is(tag)) {
                return tag;
            }
        }
        return null;
    }

    public static boolean isOpen(TagKey<Item> tag) {
        return OPEN.contains(tag);
    }

    public static void toggle(TagKey<Item> tag) {
        if (!OPEN.remove(tag)) {
            OPEN.add(tag);
        }
    }

    public static void clearOpen() {
        OPEN.clear();
    }

    public Built build() {
        List<ItemStack> shown = new ArrayList<>();
        List<List<ItemStack>> covers = new ArrayList<>();
        for (Object o : template) {
            if (o instanceof FoldSlot slot) {
                shown.add(slot.face());
                List<ItemStack> faceCovers = new ArrayList<>();
                faceCovers.add(slot.face());
                faceCovers.addAll(slot.members());
                covers.add(faceCovers);
                if (slot.isExpanded()) {
                    for (ItemStack member : slot.members()) {
                        shown.add(member);
                        covers.add(List.of(member));
                    }
                }
            } else if (o instanceof ItemStack stack) {
                shown.add(stack);
                covers.add(List.of(stack));
            }
        }
        return new Built(shown, covers);
    }

    public void locateDots(List<ItemStack> laid) {
        dotByIndex.clear();
        for (FoldSlot slot : groups) {
            for (int index = 0; index < laid.size(); index++) {
                if (laid.get(index) == slot.face()) {
                    dotByIndex.put(index, slot);
                    break;
                }
            }
        }
    }

    public Map<Integer, FoldSlot> dotIndices() {
        return dotByIndex;
    }
}
