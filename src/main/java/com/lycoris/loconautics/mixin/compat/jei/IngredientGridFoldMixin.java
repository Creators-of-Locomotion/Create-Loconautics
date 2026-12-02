package com.lycoris.loconautics.mixin.compat.jei;

import com.lycoris.loconautics.client.creativetab.CreativeFold;
import com.lycoris.loconautics.client.creativetab.FoldSlot;
import com.lycoris.loconautics.client.creativetab.JeiFold;
import mezz.jei.common.util.ImmutableRect2i;
import mezz.jei.gui.overlay.IngredientGrid;
import mezz.jei.gui.overlay.IngredientListSlot;
import mezz.jei.gui.overlay.elements.IElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.stream.Stream;

@Mixin(IngredientGrid.class)
public abstract class IngredientGridFoldMixin {
    @Shadow
    @Final
    private boolean searchable;

    @Shadow
    public abstract Stream<IngredientListSlot> getSlots();

    @Inject(method = "draw", at = @At("TAIL"))
    private void loconautics$drawFolds(Minecraft minecraft, GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (!searchable) {
            return;
        }
        List<IngredientListSlot> slots = getSlots().toList();
        for (IngredientListSlot slot : slots) {
            IElement<?> element = slot.getElement();
            if (element != null && JeiFold.isInside(element)) {
                ImmutableRect2i area = slot.getRenderArea();
                graphics.fill(area.getX(), area.getY(), area.getX() + 16, area.getY() + 16, 0x40FFFFFF);
            }
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        for (IngredientListSlot slot : slots) {
            IElement<?> element = slot.getElement();
            FoldSlot fold = element == null ? null : JeiFold.faceOf(element);
            if (fold != null) {
                ImmutableRect2i area = slot.getRenderArea();
                CreativeFold.drawDot(graphics, area.getX(), area.getY(), fold.isExpanded());
            }
        }
        graphics.pose().popPose();
    }
}
