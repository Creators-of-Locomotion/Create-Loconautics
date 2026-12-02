package com.lycoris.loconautics.content.controls.panel;

import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.simibubi.create.foundation.utility.IInteractionChecker;
import net.minecraft.world.entity.player.Player;

public record PanelSlotTarget(PanelBlockEntity panel, QuadrantSlot slot) implements IInteractionChecker {

    public boolean hasFrequency() {
        return panel.getPart(slot) instanceof RedstoneLinkedPart;
    }

    @Override
    public boolean canPlayerUse(Player player) {
        return !panel.isRemoved() && panel.hasPart(slot);
    }
}
