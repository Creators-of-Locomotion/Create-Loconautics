package com.lycoris.loconautics.client.creativetab;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class FoldSlot {
    private final TagKey<Item> tag;
    private final ItemStack face;
    private final List<ItemStack> members;
    private final List<Object> inside;

    public FoldSlot(TagKey<Item> tag, ItemStack face, List<ItemStack> members, List<?> inside) {
        this.tag = tag;
        this.face = face;
        this.members = List.copyOf(members);
        this.inside = List.<Object>copyOf(inside);
    }

    public TagKey<Item> tag() {
        return tag;
    }

    public ItemStack face() {
        return face;
    }

    public List<ItemStack> members() {
        return members;
    }

    public List<Object> inside() {
        return inside;
    }

    public boolean isExpanded() {
        return CreativeFold.isOpen(tag);
    }

    public int shownAfterFace() {
        if (!isExpanded()) {
            return 0;
        }
        int count = 0;
        for (Object o : inside) {
            count++;
            if (o instanceof FoldSlot sub) {
                count += sub.shownAfterFace();
            }
        }
        return count;
    }
}
