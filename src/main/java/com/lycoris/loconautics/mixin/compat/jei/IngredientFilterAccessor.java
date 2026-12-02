package com.lycoris.loconautics.mixin.compat.jei;

import mezz.jei.gui.ingredients.IngredientFilter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(IngredientFilter.class)
public interface IngredientFilterAccessor {
    @Invoker("notifyListenersOfChange")
    void loconautics$notifyChange();
}
