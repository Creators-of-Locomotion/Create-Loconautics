package com.lycoris.loconautics.client;

import com.lycoris.loconautics.config.LoconauticsConfig;
import com.lycoris.loconautics.content.headlight.HeadlightBlockEntity;
import net.minecraft.client.Minecraft;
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
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        for (HeadlightBlockEntity light : HeadlightBlockEntity.TRACKER.all()) {
            if (light.getLevel() != level) {
                HeadlightBlockEntity.TRACKER.remove(light);
                continue;
            }
            BlockPos pos = light.getBlockPos();
            if (light.isRemoved()) {
                HeadlightBlockEntity.TRACKER.remove(light);
                if (level.isLoaded(pos)) apply(level, pos, 0);
                continue;
            }
            apply(level, pos, enabled ? brightest(light) : 0);
        }
    }

    private static int brightest(HeadlightBlockEntity light) {
        return Arrays.stream(light.slots())
                .filter(slot -> light.getPart(slot) != null && light.getPart(slot).light().on())
                .mapToInt(light::power)
                .max().orElse(0);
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
