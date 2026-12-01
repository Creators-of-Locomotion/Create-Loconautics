package com.lycoris.loconautics.content.boiler.bogey;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.client.BoilerBogeyClient;
import com.lycoris.loconautics.common.track.Gauge;
import com.lycoris.loconautics.compat.Mods;
import com.lycoris.loconautics.content.boiler.BoilerBlocks;
import com.lycoris.loconautics.content.casingpicker.BogeyChoice;
import com.simibubi.create.content.trains.bogey.BogeySizes;
import com.simibubi.create.content.trains.bogey.BogeyStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class BoilerBogeyStyles {
    public static final ResourceLocation CYCLE_GROUP = LoconauticsConstants.id("boiler");

    public static final BogeyStyle BOILER = gauged(Gauge.STANDARD, "boiler");

    public static final BogeyStyle BOILER_NARROW = Mods.RAILWAYS.isLoaded()
            ? gauged(Gauge.NARROW, "boiler_narrow") : null;

    public static final BogeyStyle BOILER_WIDE = Mods.RAILWAYS.isLoaded()
            ? gauged(Gauge.WIDE, "boiler_wide") : null;

    public static final BogeyChoice CHOICE = new BogeyChoice(BOILER, BogeySizes.SMALL);

    private BoilerBogeyStyles() {
    }

    private static BogeyStyle gauged(Gauge gauge, String name) {
        return new BogeyStyle.Builder(LoconauticsConstants.id(name), CYCLE_GROUP)
                .displayName(Component.translatable("loconautics.bogey.style." + name))
                .size(BogeySizes.SMALL, BoilerBlocks.BOILER_BOGEY::get, () -> () -> BoilerBogeyClient.smallRenderer(gauge))
                .build();
    }

    public static BogeyStyle styleOf(Gauge gauge) {
        return switch (gauge) {
            case STANDARD -> BOILER;
            case NARROW -> BOILER_NARROW;
            case WIDE -> BOILER_WIDE;
        };
    }

    public static Gauge gaugeOf(BogeyStyle style) {
        if (style != null && style == BOILER_NARROW) return Gauge.NARROW;
        if (style != null && style == BOILER_WIDE) return Gauge.WIDE;
        return Gauge.STANDARD;
    }

    public static boolean isBoiler(BogeyStyle style) {
        return style == BOILER || style == BOILER_NARROW || style == BOILER_WIDE;
    }

    public static void init() {
    }
}
