package com.lycoris.loconautics.client.creativetab;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class FoldSlot {
    private final TagKey<Item> tag;
    private final ItemStack face;
    private final List<ItemStack> members;

    public FoldSlot(TagKey<Item> tag, ItemStack face, List<ItemStack> members) {
        this.tag = tag;
        this.face = face;
        this.members = List.copyOf(members);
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

    public boolean isExpanded() {
        return CreativeFold.isOpen(tag);
    }
}
