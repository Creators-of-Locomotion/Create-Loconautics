package com.lycoris.loconautics.compat;

import net.neoforged.fml.loading.LoadingModList;

public enum Mods {
    BURNT("burnt"),
    COMPUTERCRAFT("computercraft"),
    CREATE_BIG_CANNONS("createbigcannons"),
    CREATE_PROPULSION("createpropulsion"),
    CREATE_RAILWAYS_NAVIGATOR("createrailwaysnavigator"),
    CURIOS("curios"),
    HULLSTEEL("hullsteel"),
    IRIS("iris"),
    RAILWAYS("railways");

    private final boolean loaded;

    Mods(String id) {
        loaded = LoadingModList.get().getModFileById(id) != null;
    }

    public boolean isLoaded() {
        return loaded;
    }
}
