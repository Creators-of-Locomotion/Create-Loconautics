package com.lycoris.loconautics.content.quadrant;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.frequency.BindFrequencyScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class LightLinkScreen extends BindFrequencyScreen<LightLinkTarget, LightLinkMenu> {
    private static final ResourceLocation TEXTURE = LoconauticsConstants.id("textures/gui/frequency/frequency_bind_1.png");

    public LightLinkScreen(LightLinkMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, TEXTURE, 214, 66, 214, 98, 19, 71, 31, 157, 179);
    }
}
