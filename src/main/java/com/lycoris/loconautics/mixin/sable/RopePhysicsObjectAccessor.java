package com.lycoris.loconautics.mixin.sable;

import dev.ryanhcode.sable.api.physics.object.rope.RopePhysicsObject;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = RopePhysicsObject.class, remap = false)
public interface RopePhysicsObjectAccessor {
    @Accessor("points")
    ObjectList<Vector3d> loconautics$points();
}
