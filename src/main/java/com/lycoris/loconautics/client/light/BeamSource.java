package com.lycoris.loconautics.client.light;

import net.minecraft.world.phys.Vec3;

public interface BeamSource {
    void submit(float partialTick, Vec3 camera);
}
