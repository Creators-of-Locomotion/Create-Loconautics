package com.lycoris.loconautics.client.creativetab;

import com.lycoris.loconautics.common.experimental.ExperimentalFeature;
import net.minecraft.client.gui.GuiGraphics;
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
    private static int version;

    private final List<Object> template = new ArrayList<>();
    private final List<FoldSlot> groups = new ArrayList<>();
    private final Map<Integer, FoldSlot> dotByIndex = new LinkedHashMap<>();

    public record Built(List<ItemStack> shown, List<List<ItemStack>> covers) {
    }

    public CreativeFold(List<ItemStack> displayItems, List<CreativeFoldLoader.Group> folds) {
        Set<TagKey<Item>> folded = new HashSet<>();
        for (ItemStack stack : displayItems) {
            if (stack.isEmpty()) {
                continue;
            }
            CreativeFoldLoader.Group match = firstMatch(stack, folds);
            if (match == null) {
                template.add(stack);
                continue;
            }
            if (folded.contains(match.tag())) {
                continue;
            }
            List<ItemStack> members = members(match.tag());
            if (members.size() < 2) {
                template.add(stack);
                continue;
            }
            FoldSlot slot = new FoldSlot(match.tag(), stack, members, inside(stack, members, match.subs()));
            folded.add(match.tag());
            template.add(slot);
            groups.add(slot);
        }
    }

    private static List<ItemStack> members(TagKey<Item> tag) {
        List<ItemStack> members = new ArrayList<>();
        for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
            if (!ExperimentalFeature.disabled(holder.value())) {
                members.add(new ItemStack(holder.value()));
            }
        }
        return members;
    }

    // a red face gives red sub faces
    private List<Object> inside(ItemStack face, List<ItemStack> members, List<TagKey<Item>> subs) {
        if (subs.isEmpty()) {
            return new ArrayList<>(members);
        }
        List<List<ItemStack>> subMembers = new ArrayList<>();
        int faceIndex = 0;
        for (TagKey<Item> sub : subs) {
            List<ItemStack> list = members(sub);
            subMembers.add(list);
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).is(face.getItem())) {
                    faceIndex = i;
                }
            }
        }
        List<Object> inside = new ArrayList<>();
        Set<Item> inSubs = new HashSet<>();
        for (int s = 0; s < subs.size(); s++) {
            List<ItemStack> list = subMembers.get(s);
            list.forEach(member -> inSubs.add(member.getItem()));
            if (list.size() == 1) {
                inside.add(list.getFirst());
            } else if (list.size() > 1) {
                ItemStack subFace = list.get(Math.min(faceIndex, list.size() - 1)).copy();
                FoldSlot slot = new FoldSlot(subs.get(s), subFace, list, list);
                inside.add(slot);
                groups.add(slot);
            }
        }
        for (ItemStack member : members) {
            if (!inSubs.contains(member.getItem())) {
                inside.add(member);
            }
        }
        return inside;
    }

    private static CreativeFoldLoader.Group firstMatch(ItemStack stack, List<CreativeFoldLoader.Group> folds) {
        for (CreativeFoldLoader.Group fold : folds) {
            if (stack.is(fold.tag())) {
                return fold;
            }
        }
        return null;
    }

    public static boolean isOpen(TagKey<Item> tag) {
        return OPEN.contains(tag);
    }

    public static int version() {
        return version;
    }

    public static void drawDot(GuiGraphics graphics, int ax, int ay, boolean expanded) {
        graphics.fill(ax + 11, ay + 11, ax + 16, ay + 16, 0xFF202020);
        graphics.fill(ax + 12, ay + 13, ax + 15, ay + 14, 0xFFFFFFFF);
        if (!expanded) {
            graphics.fill(ax + 13, ay + 12, ax + 14, ay + 15, 0xFFFFFFFF);
        }
    }

    public static void toggle(TagKey<Item> tag) {
        version++;
        if (!OPEN.remove(tag)) {
            OPEN.add(tag);
        }
    }

    public static void clearOpen() {
        version++;
        OPEN.clear();
    }

    public Built build(boolean inline) {
        List<ItemStack> shown = new ArrayList<>();
        List<List<ItemStack>> covers = new ArrayList<>();
        for (Object o : template) {
            add(o, shown, covers, inline);
        }
        return new Built(shown, covers);
    }

    private static void add(Object o, List<ItemStack> shown, List<List<ItemStack>> covers, boolean inline) {
        if (o instanceof FoldSlot slot) {
            shown.add(slot.face());
            List<ItemStack> faceCovers = new ArrayList<>();
            faceCovers.add(slot.face());
            faceCovers.addAll(slot.members());
            covers.add(faceCovers);
            if (inline && slot.isExpanded()) {
                for (Object inner : slot.inside()) {
                    add(inner, shown, covers, inline);
                }
            }
        } else if (o instanceof ItemStack stack) {
            shown.add(stack);
            covers.add(List.of(stack));
        }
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
