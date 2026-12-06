package com.lycoris.loconautics.client;

import com.lycoris.loconautics.content.controls.panel.PanelBlockItem;
import com.simibubi.create.AllSpecialTextures;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class PanelBindOutline {
    private static final String HELD_SLOT = "loconautics:panel_bind_held";

    private static final String SHOWN_SLOT = "loconautics:panel_bind_shown";

    private static final int COLOR = 0x6886c5;

    private static List<BlockPos> shown = List.of();

    @Nullable
    private static ResourceKey<Level> shownDimension;

    private PanelBindOutline() {
    }

    public static boolean isShown(List<BlockPos> targets) {
        Level level = Minecraft.getInstance().level;
        return level != null && targets.equals(shown) && level.dimension().equals(shownDimension);
    }

    public static boolean toggle(List<BlockPos> targets) {
        Level level = Minecraft.getInstance().level;
        if (level == null || isShown(targets)) {
            shown = List.of();
            return false;
        }
        shown = List.copyOf(targets);
        shownDimension = level.dimension();
        return true;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            shown = List.of();
            return;
        }
        List<BlockPos> held = heldTargets(player, mc.level);
        outline(HELD_SLOT, held);
        if (!shown.equals(held) && isShown(shown)) outline(SHOWN_SLOT, shown);
    }

    private static void outline(String slot, List<BlockPos> targets) {
        for (int i = 0; i < targets.size(); i++) {
            Outliner.getInstance().chaseAABB(slot + i, new AABB(targets.get(i)))
                    .colored(COLOR)
                    .withFaceTextures(AllSpecialTextures.CHECKERED, AllSpecialTextures.HIGHLIGHT_CHECKERED)
                    .lineWidth(1 / 16f);
        }
    }

    private static List<BlockPos> heldTargets(LocalPlayer player, Level level) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof PanelBlockItem item) || PanelBlockItem.boundElsewhere(stack, level)) continue;
            List<BlockPos> targets = item.boundTargets(stack);
            if (!targets.isEmpty()) return targets;
        }
        return List.of();
    }
}
