package com.lycoris.loconautics.content.quadrant;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

public final class QuadrantFrame {
    private QuadrantFrame() {}

    public static void place(PoseStack ms, BlockState state) {
        AttachFace face = state.getValue(QuadrantBlock.FACE);
        Direction facing = state.getValue(QuadrantBlock.FACING);

        int pitch = face == AttachFace.WALL ? 90 : face == AttachFace.CEILING ? 180 : 0;
        int yaw = (facing.get2DDataValue() + 2) % 4 * 90 + (face == AttachFace.CEILING ? 180 : 0);

        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(-Mth.wrapDegrees(yaw)));
        ms.mulPose(Axis.XP.rotationDegrees(-pitch));
        ms.translate(-0.5, -0.5, -0.5);
    }
}
