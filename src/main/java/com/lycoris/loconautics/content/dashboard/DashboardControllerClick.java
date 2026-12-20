package com.lycoris.loconautics.content.dashboard;

import com.lycoris.loconautics.LoconauticsConstants;
import com.simibubi.create.AllItems;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = LoconauticsConstants.MOD_ID)
public final class DashboardControllerClick {
    private DashboardControllerClick() {
    }

    // the linked controller answers every block click itself, so the board never saw it
    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!AllItems.LINKED_CONTROLLER.isIn(event.getItemStack())) return;
        if (!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof DashboardBlock)) return;
        event.setUseItem(TriState.FALSE);
        event.setUseBlock(TriState.TRUE);
    }
}
