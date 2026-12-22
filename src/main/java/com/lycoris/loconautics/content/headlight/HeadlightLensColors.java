package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.common.light.LightSettings;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

public final class HeadlightLensColors {
    private static final int[] RAMP_TOP = {
            0xFFFFFF, 0xCD853B, 0xD971BB, 0x5DBBC7, 0xE7C450, 0x6DB243, 0xF5B7C2, 0x4B5559,
            0x9D9D94, 0x2FA6A6, 0xA360BB, 0x4772B7, 0x8A654D, 0x2B8043, 0xB04444, 0x34343A,
    };

    private static final int OFF_RGB = 0x74767A;

    private static final int[] BEAM = new int[RAMP_TOP.length];

    static {
        for (int i = 0; i < RAMP_TOP.length; i++) {
            BEAM[i] = brighten(RAMP_TOP[i]);
        }
    }

    private HeadlightLensColors() {
    }

    public static int beam(@Nullable DyeColor lens) {
        return lens == null ? LightSettings.DEFAULT_RGB : BEAM[lens.getId()];
    }

    public static int shade(@Nullable DyeColor lens, int power) {
        float share = Math.max(0, Math.min(15, power)) / 15.0f;
        int on = beam(lens);
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int off = OFF_RGB >> shift & 0xFF;
            rgb |= Math.round(off + ((on >> shift & 0xFF) - off) * share) << shift;
        }
        return rgb;
    }

    private static int brighten(int rgb) {
        int r = rgb >> 16 & 0xFF;
        int g = rgb >> 8 & 0xFF;
        int b = rgb & 0xFF;
        float scale = 255.0f / Math.max(1, Math.max(r, Math.max(g, b)));
        return Math.round(r * scale) << 16 | Math.round(g * scale) << 8 | Math.round(b * scale);
    }
}
