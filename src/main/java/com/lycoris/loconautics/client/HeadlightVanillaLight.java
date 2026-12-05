package com.lycoris.loconautics.client;

import com.lycoris.loconautics.config.LoconauticsConfig;
import com.lycoris.loconautics.content.headlight.HeadlightBlockEntity;
import com.lycoris.loconautics.content.headlight.HeadlightTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.neoforged.neoforge.common.world.AuxiliaryLightManager;

import java.util.Arrays;

public final class HeadlightVanillaLight {
    private HeadlightVanillaLight() {
    }

    public static boolean enabled() {
        return LoconauticsConfig.CLIENT_SPEC.isLoaded() && LoconauticsConfig.HEADLIGHT_VANILLA_LIGHT.get();
    }

    public static void tick() {
        boolean enabled = enabled();
        for (HeadlightBlockEntity light : HeadlightTracker.all()) {
            Level level = light.getLevel();
            if (level == null) continue;
            BlockPos pos = light.getBlockPos();
            if (light.isRemoved()) {
                HeadlightTracker.remove(light);
                if (level.isLoaded(pos)) apply(level, pos, 0);
                continue;
            }
            apply(level, pos, enabled && lit(light) ? level.getBestNeighborSignal(pos) : 0);
        }
    }

    private static boolean lit(HeadlightBlockEntity light) {
        return Arrays.stream(light.slots())
                .map(light::getPart)
                .anyMatch(part -> part != null && part.light().on());
    }

    private static void apply(Level level, BlockPos pos, int value) {
        AuxiliaryLightManager lights = level.getAuxLightManager(pos);
        if (lights == null) return;
        if (lights.getLightAt(pos) != value) {
            lights.setLightAt(pos, value);
        } else if (level.getBrightness(LightLayer.BLOCK, pos) < value) {
            level.getChunkSource().getLightEngine().checkBlock(pos);
        }
    }
}
