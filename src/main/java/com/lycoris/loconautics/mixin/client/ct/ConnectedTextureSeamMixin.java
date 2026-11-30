package com.lycoris.loconautics.mixin.client.ct;

import com.lycoris.loconautics.content.block.seam.SeamClient;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// also covers behaviours that override connectsTo
@Mixin(ConnectedTextureBehaviour.class)
public abstract class ConnectedTextureSeamMixin {
    @Inject(method = "testConnection", at = @At("HEAD"), cancellable = true)
    private void loconautics$severedSeam(BlockAndTintGetter reader, BlockPos pos, BlockState state, Direction face,
                                         Direction horizontal, Direction vertical, int sh, int sv,
                                         CallbackInfoReturnable<Boolean> cir) {
        Direction across = sh == 0 ? null : sh < 0 ? horizontal.getOpposite() : horizontal;
        Direction along = sv == 0 ? null : sv < 0 ? vertical.getOpposite() : vertical;
        if (SeamClient.cuts(reader, pos, across, along)) cir.setReturnValue(false);
    }
}
