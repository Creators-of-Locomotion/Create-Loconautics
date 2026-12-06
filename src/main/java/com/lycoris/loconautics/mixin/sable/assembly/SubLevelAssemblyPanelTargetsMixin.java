package com.lycoris.loconautics.mixin.sable.assembly;

import com.lycoris.loconautics.content.controls.panel.PanelMoves;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
public abstract class SubLevelAssemblyPanelTargetsMixin {
    // every assembly, disassembly and split goes through here, only our own panels are touched
    @Inject(method = "moveBlocks", at = @At("TAIL"))
    private static void loconautics$followPanelTargets(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform,
                                                       Iterable<BlockPos> blocks, CallbackInfo ci) {
        PanelMoves.moved(level, transform, blocks);
    }
}
