package com.lycoris.loconautics.client;

import com.lycoris.loconautics.client.boilerbogey.BoilerBogeyRenderer;
import com.lycoris.loconautics.client.boilerbogey.BoilerBogeyVisual;
import com.lycoris.loconautics.common.track.Gauge;
import com.simibubi.create.content.trains.bogey.BogeyStyle;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class BoilerBogeyClient {

    private BoilerBogeyClient() {
    }

    // stand in, the steam bogey draws like creates small bogey until it has its own model
    public static BogeyStyle.SizeRenderer smallRenderer(Gauge gauge) {
        return new BogeyStyle.SizeRenderer(new BoilerBogeyRenderer(gauge),
                (ctx, partialTick, inContraption) -> new BoilerBogeyVisual(gauge, ctx, partialTick, inContraption));
    }
}
