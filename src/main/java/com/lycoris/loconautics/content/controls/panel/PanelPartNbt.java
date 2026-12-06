package com.lycoris.loconautics.content.controls.panel;

import java.util.List;
import com.lycoris.loconautics.content.controls.panel.style.PanelStyleSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

public final class PanelPartNbt {

    private PanelPartNbt() {}

    public static List<BlockPos> readLinks(CompoundTag tag) {
        return PanelTargets.read(tag, "Link");
    }

    public static int readBody(CompoundTag tag, int fallback) {
        return Mth.clamp(tag.contains("Body") ? tag.getInt("Body") : fallback, 0, PanelPartType.BODY_VARIANTS - 1);
    }

    public static int readColor(CompoundTag tag, String key, int fallback) {
        return Mth.clamp(tag.contains(key) ? tag.getInt(key) : fallback, 0, PanelPartType.PALETTE_COLORS - 1);
    }

    public static int readStyle(CompoundTag tag, PanelStyleSet set, int fallback) {
        return set.clamp(tag.contains("Style") ? tag.getInt("Style") : fallback);
    }

    public static int readOptions(CompoundTag tag, PanelStyleSet set, int fallback) {
        return set.clampOptions(tag.contains("Options") ? tag.getInt("Options") : fallback);
    }

    public static void writeAppearance(CompoundTag tag, List<BlockPos> links, int body, String colorKey,
                                       int color, int style, int options) {
        PanelTargets.write(tag, links);
        tag.putInt("Body", body);
        tag.putInt(colorKey, color);
        tag.putInt("Style", style);
        tag.putInt("Options", options);
    }
}
