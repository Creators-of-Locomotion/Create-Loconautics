package com.lycoris.loconautics.content.quadrant;

import net.minecraft.world.entity.player.Player;

public record LightLinkTarget(SlotBlockEntity<?, ?> be, int slot) {
    private static final double REACH = 4.0;

    public boolean canPlayerUse(Player player) {
        return !be.isRemoved() && be.hasPartAt(slot) && !player.isSpectator() && player.getAbilities().mayBuild
                && player.canInteractWithBlock(be.getBlockPos(), REACH);
    }
}
