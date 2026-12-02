package com.lycoris.loconautics.mixin.compat.jei;

import com.lycoris.loconautics.client.creativetab.CreativeFold;
import com.lycoris.loconautics.client.creativetab.JeiFold;
import mezz.jei.gui.ingredients.IngredientFilter;
import mezz.jei.gui.overlay.elements.IElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(IngredientFilter.class)
public abstract class IngredientFilterFoldMixin {
    @Shadow
    public abstract void invalidateCache();

    @Unique
    private boolean loconautics$registered;
    @Unique
    private List<IElement<?>> loconautics$source;
    @Unique
    private int loconautics$version = -1;
    @Unique
    private List<IElement<?>> loconautics$folded;

    @Inject(method = "getElements", at = @At("RETURN"), cancellable = true)
    private void loconautics$fold(CallbackInfoReturnable<List<IElement<?>>> cir) {
        if (!loconautics$registered) {
            loconautics$registered = true;
            JeiFold.onRefresh(() -> {
                invalidateCache();
                ((IngredientFilterAccessor) (Object) this).loconautics$notifyChange();
            });
        }
        List<IElement<?>> source = cir.getReturnValue();
        int version = CreativeFold.version();
        if (source != loconautics$source || version != loconautics$version || loconautics$folded == null) {
            loconautics$folded = JeiFold.fold(source);
            loconautics$source = source;
            loconautics$version = version;
        }
        cir.setReturnValue(loconautics$folded);
    }
}
