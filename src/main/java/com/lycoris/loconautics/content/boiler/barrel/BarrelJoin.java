package com.lycoris.loconautics.content.boiler.barrel;

import net.minecraft.util.StringRepresentable;

public enum BarrelJoin implements StringRepresentable {
    NONE("none"),
    JOINED("joined"),
    CUT("cut");

    private final String name;

    BarrelJoin(String name) {
        this.name = name;
    }

    public static BarrelJoin of(boolean connect, boolean autoJoins) {
        if (connect) {
            return JOINED;
        }
        return autoJoins ? CUT : NONE;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
