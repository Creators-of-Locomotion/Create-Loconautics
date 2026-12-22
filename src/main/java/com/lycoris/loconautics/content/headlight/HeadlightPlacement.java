package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.common.light.LightSettings;
import com.lycoris.loconautics.content.quadrant.QuadrantBlock;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public record HeadlightPlacement(QuadrantSlot key, HeadlightAlign align) {
    public static HeadlightPlacement aim(HeadlightType type, BlockState state, BlockPos pos, Vec3 click) {
        int[] cell = QuadrantBlock.getTargetedCell(pos, state, click);
        boolean midX = type.centerOnly() || cell[0] == 1;
        boolean midY = type.centerOnly() || (!type.column() && cell[1] == 1);
        HeadlightAlign align = HeadlightAlign.of(midX, midY);
        QuadrantSlot corner = QuadrantSlot.of(cell[0] == 2 ? 1 : 0, cell[1] == 2 ? 1 : 0);
        return new HeadlightPlacement(type.anchor(align.key(corner)), align);
    }

    public HeadlightPart part() {
        return new HeadlightPart(null, LightSettings.DEFAULT, align);
    }
}
