package com.lycoris.loconautics.content.smokestack;

import com.simibubi.create.AllItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import org.jetbrains.annotations.Nullable;

public enum StackTrim implements StringRepresentable {
    NONE("none", null),
    BRASS("brass", ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "plates/brass"))),
    ZINC("zinc", ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "ingots/zinc"))),
    COPPER("copper", ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "plates/copper")));

    public static final String STEEL = "steel";

    private final String name;
    private final TagKey<Item> material;

    StackTrim(String name, TagKey<Item> material) {
        this.name = name;
        this.material = material;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public String look(String color) {
        if (this == NONE) {
            return color;
        }
        return color.equals(STEEL) ? name : color + "_" + name;
    }

    @Nullable
    public static StackTrim of(ItemStack stack) {
        for (StackTrim trim : values()) {
            if (trim.material != null && stack.is(trim.material)) {
                return trim;
            }
        }
        return null;
    }

    public ItemStack stackOf(Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.BLOCK_STATE,
                BlockItemStateProperties.EMPTY.with(TrimmedSmokestackBlock.TRIM, this));
        return stack;
    }

    public ItemStack refund() {
        return switch (this) {
            case NONE -> ItemStack.EMPTY;
            case BRASS -> AllItems.BRASS_SHEET.asStack();
            case ZINC -> AllItems.ZINC_INGOT.asStack();
            case COPPER -> AllItems.COPPER_SHEET.asStack();
        };
    }
}
