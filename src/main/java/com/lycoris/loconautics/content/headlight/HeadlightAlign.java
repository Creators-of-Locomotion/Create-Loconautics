package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

public enum HeadlightAlign implements StringRepresentable {
    CORNER(false, false),
    MID_X(true, false),
    MID_Y(false, true),
    CENTER(true, true);

    public final boolean centersX;
    public final boolean centersZ;

    HeadlightAlign(boolean centersX, boolean centersZ) {
        this.centersX = centersX;
        this.centersZ = centersZ;
    }

    public static HeadlightAlign of(boolean centersX, boolean centersZ) {
        return centersX ? (centersZ ? CENTER : MID_X) : (centersZ ? MID_Y : CORNER);
    }

    public static HeadlightAlign byName(@Nullable String name) {
        for (HeadlightAlign align : values()) {
            if (align.getSerializedName().equals(name)) return align;
        }
        return CORNER;
    }

    public QuadrantSlot key(QuadrantSlot slot) {
        return QuadrantSlot.of(centersX ? 1 : slot.xOffset, centersZ ? 1 : slot.yOffset);
    }

    public Set<QuadrantSlot> spread(Set<QuadrantSlot> base) {
        if (this == CENTER) return EnumSet.allOf(QuadrantSlot.class);
        Set<QuadrantSlot> out = EnumSet.copyOf(base);
        for (QuadrantSlot slot : base) {
            if (centersX) out.add(slot.flipX());
            if (centersZ) out.add(slot.flipY());
        }
        return out;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
