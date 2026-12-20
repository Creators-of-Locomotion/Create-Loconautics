package com.lycoris.loconautics.mixin.create.controller;

import com.lycoris.loconautics.content.dashboard.DashboardBlockEntity;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerPacketBase;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerStopLecternPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LinkedControllerPacketBase.class, remap = false)
public abstract class LinkedControllerDashboardPacketMixin {
    @Shadow
    private BlockPos lecternPos;

    @Shadow
    protected abstract void handleItem(ServerPlayer player, ItemStack heldItem);

    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void loconautics$dashboard(ServerPlayer player, CallbackInfo ci) {
        if (lecternPos == null || !player.level().isLoaded(lecternPos)
                || !(player.level().getBlockEntity(lecternPos) instanceof DashboardBlockEntity board)) {
            return;
        }
        ci.cancel();
        if ((Object) this instanceof LinkedControllerStopLecternPacket) {
            if (board.isUsedBy(player)) board.stopUsing(player);
        } else if (board.isUsedBy(player)) {
            handleItem(player, board.usedController());
        }
    }
}
