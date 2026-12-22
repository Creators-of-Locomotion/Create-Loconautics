package com.lycoris.loconautics.client.copycat;

import com.lycoris.loconautics.content.copycatlight.CopycatLightBlockEntity;
import com.lycoris.loconautics.content.copycatlight.LightCube;
import com.lycoris.loconautics.content.copycatlight.Octant;
import com.lycoris.loconautics.content.headlight.HeadlightLensColors;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class CopycatLightTint {
    public static final int LENS_TINT = 100;
    public static final int DONOR_TINT = 1000;

    private CopycatLightTint() {
    }

    public static int item(ItemStack stack, int tintIndex) {
        Octant[] octants = Octant.values();
        int slot = tintIndex >= DONOR_TINT ? tintIndex / DONOR_TINT - 1 : tintIndex - LENS_TINT;
        LightCube cube = slot >= 0 && slot < octants.length ? CopycatLightStacks.cubes(stack).get(octants[slot]) : null;
        if (cube == null) return -1;
        if (tintIndex >= DONOR_TINT) {
            return cube.hasMaterial() ? Minecraft.getInstance().getBlockColors().getColor(cube.material(), null, null,
                    tintIndex % DONOR_TINT) : -1;
        }
        return tintIndex >= LENS_TINT ? HeadlightLensColors.shade(cube.lens(), 0) : -1;
    }

    public static int color(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        if (level == null || pos == null || !(level.getBlockEntity(pos) instanceof CopycatLightBlockEntity light)) {
            return -1;
        }
        if (tintIndex >= DONOR_TINT) {
            Octant[] octants = Octant.values();
            int index = tintIndex / DONOR_TINT - 1;
            LightCube cube = index < octants.length ? light.getPart(octants[index]) : null;
            if (cube == null || !cube.hasMaterial()) return -1;
            return Minecraft.getInstance().getBlockColors().getColor(cube.material(), level, pos, tintIndex % DONOR_TINT);
        }
        if (tintIndex >= LENS_TINT) {
            Octant[] octants = Octant.values();
            if (tintIndex - LENS_TINT >= octants.length) return -1;
            Octant octant = octants[tintIndex - LENS_TINT];
            LightCube cube = light.getPart(octant);
            if (cube == null) return -1;
            return HeadlightLensColors.shade(cube.lens(), cube.light().on() ? light.power(octant) : 0);
        }
        return -1;
    }
}
