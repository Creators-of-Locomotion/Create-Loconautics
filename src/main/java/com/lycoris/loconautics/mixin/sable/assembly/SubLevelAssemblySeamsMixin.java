package com.lycoris.loconautics.mixin.sable.assembly;

import com.lycoris.loconautics.content.block.seam.SeamMoves;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
public abstract class SubLevelAssemblySeamsMixin {
    @Inject(method = "moveBlocks", at = @At("RETURN"))
    private static void loconautics$carrySeams(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform,
                                               Iterable<BlockPos> blocks, CallbackInfo ci) {
        SeamMoves.carry(level, transform, blocks);
    }
}
