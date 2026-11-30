package com.lycoris.loconautics.mixin.client.ct;

import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CTModel.class)
public interface CTModelAccessor {
    @Accessor("behaviour")
    ConnectedTextureBehaviour loconautics$behaviour();
}
