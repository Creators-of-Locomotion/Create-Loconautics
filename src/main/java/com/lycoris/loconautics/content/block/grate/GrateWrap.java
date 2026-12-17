package com.lycoris.loconautics.content.block.grate;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum GrateWrap implements StringRepresentable {
    NONE, AMETHYST, COPPER, DIAMOND, EMERALD, GOLD, OBSIDIAN, REDSTONE, ZINC;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
