package com.lycoris.loconautics.common.creative;

import com.lycoris.loconautics.LoconauticsConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.function.Supplier;

public final class CreativeSection {

    private final String id;
    private final DeferredHolder<CreativeModeTab, CreativeModeTab> tab;
    private final boolean centered;
    private final Supplier<? extends Item> first;
    private int row = -1;

    CreativeSection(String id, DeferredHolder<CreativeModeTab, CreativeModeTab> tab, boolean centered,
                    Supplier<? extends Item> first) {
        this.id = id;
        this.tab = tab;
        this.centered = centered;
        this.first = first;
    }

    public Component title() {
        if (id.equals("boilerworks") || id.equals("dieselworks")) {
            return Component.literal(Character.toUpperCase(id.charAt(0)) + id.substring(1));
        }
        return Component.translatable("creative_section.loconautics." + id);
    }

    public ResourceLocation sprite() {
        return LoconauticsConstants.id("section_banner_" + id);
    }

    public int row() {
        return row;
    }

    public boolean centered() {
        return centered;
    }

    public boolean isIn(CreativeModeTab tab) {
        return this.tab.isBound() && this.tab.get() == tab;
    }

    Item first() {
        return first.get();
    }

    void place(int row) {
        this.row = row;
    }
}
