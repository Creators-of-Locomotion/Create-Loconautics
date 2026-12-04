package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.common.light.LightSettings;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

public record HeadlightPart(@Nullable DyeColor lens, LightSettings light) {
    public HeadlightPart(@Nullable DyeColor lens) {
        this(lens, LightSettings.DEFAULT);
    }
}
