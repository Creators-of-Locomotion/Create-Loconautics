package com.lycoris.loconautics.mixin.client.rope;

import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.UUID;

// same fix as our client strands, a flashback seek back leaves newer snapshots in front and the rope hangs off them
@Mixin(value = RopeStrandHolderBehavior.class, remap = false)
public abstract class RopeStrandSeekMixin {
    @Inject(method = "receiveClientStrand", at = @At("HEAD"))
    private void loconautics$dropNewerTimeline(int interpolationTick, List<Vector3d> incomingPoints, UUID uuid,
                                               @Nullable BlockPos startAttachmentPos,
                                               @Nullable BlockPos endAttachmentPos, CallbackInfo ci) {
        ClientRopeStrand strand = ((RopeStrandHolderBehavior) (Object) this).getClientStrand();
        if (strand == null) {
            return;
        }
        for (ClientRopePoint point : strand.getPoints()) {
            if (!point.snapshots().isEmpty() && point.snapshots().getLast().interpolationTick() > interpolationTick) {
                strand.getPoints().clear();
                return;
            }
        }
    }
}
