package com.lycoris.loconautics.mixin.client.ct;

import net.minecraft.client.resources.model.BakedModel;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BakedModelWrapper.class)
public interface BakedModelWrapperAccessor {
    @Accessor("originalModel")
    BakedModel loconautics$original();
}
