package com.lycoris.loconautics.mixin.client.controller;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.lycoris.loconautics.content.dashboard.DashboardBlockEntity;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerClientHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LinkedControllerClientHandler.class, remap = false)
public abstract class LinkedControllerDashboardClientMixin {
    @Shadow
    private static BlockPos lecternPos;

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object loconautics$dashboardUser(Object released) {
        Minecraft mc = Minecraft.getInstance();
        if (lecternPos != null && mc.level.getBlockEntity(lecternPos) instanceof DashboardBlockEntity board) {
            return !board.isUsedBy(mc.player);
        }
        return released;
    }
}
