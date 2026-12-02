package com.lycoris.loconautics.network.packets.controls;

import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelPart;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.network.PacketTargets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class PanelPartEdit {

    @FunctionalInterface
    public interface Action<T extends PanelPart> {
        void apply(ServerPlayer player, PanelBlockEntity panel, QuadrantSlot slot, T part);
    }

    private PanelPartEdit() {
    }

    public static <T extends PanelPart> void run(IPayloadContext context, BlockPos panelPos, int slotIndex,
                                                 Class<T> partType, Action<T> action) {
        apply(context, panelPos, slotIndex, partType, action, true);
    }

    public static <T extends PanelPart> void use(IPayloadContext context, BlockPos panelPos, int slotIndex,
                                                 Class<T> partType, Action<T> action) {
        apply(context, panelPos, slotIndex, partType, action, false);
    }

    private static <T extends PanelPart> void apply(IPayloadContext context, BlockPos panelPos, int slotIndex,
                                                    Class<T> partType, Action<T> action, boolean edit) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (slotIndex < 0 || slotIndex >= QuadrantSlot.values().length) {
                return;
            }
            PanelBlockEntity panel = edit ? PacketTargets.editable(player, panelPos, PanelBlockEntity.class)
                    : PacketTargets.usable(player, panelPos, PanelBlockEntity.class);
            if (panel == null) {
                return;
            }
            QuadrantSlot slot = QuadrantSlot.values()[slotIndex];
            PanelPart part = panel.getPart(slot);
            if (!partType.isInstance(part)) {
                return;
            }
            action.apply(player, panel, slot, partType.cast(part));
        });
    }
}
