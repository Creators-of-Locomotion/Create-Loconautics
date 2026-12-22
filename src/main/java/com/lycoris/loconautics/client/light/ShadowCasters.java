package com.lycoris.loconautics.client.light;

import com.lycoris.loconautics.common.copycat.CopycatMaterialHolder;
import com.lycoris.loconautics.content.copycatlight.CopycatLightBlockEntity;
import com.simibubi.create.AllBlocks;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

public final class ShadowCasters {
    private ShadowCasters() {
    }

    public static boolean casts(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light) {
            return light.partCount() == light.slots().length && Arrays.stream(light.slots())
                    .allMatch(octant -> solid(light.getPart(octant).material()));
        }
        if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof CopycatMaterialHolder holder) {
            return state.isCollisionShapeFullBlock(level, pos) && solid(holder.copycat().material());
        }
        return state.canOcclude() && !cutout(state);
    }

    private static boolean solid(BlockState material) {
        return AllBlocks.COPYCAT_BASE.has(material) || material.canOcclude() && !cutout(material);
    }

    private static boolean cutout(BlockState state) {
        RenderType type = ItemBlockRenderTypes.getChunkRenderType(state);
        return type == RenderType.cutout() || type == RenderType.cutoutMipped();
    }
}
