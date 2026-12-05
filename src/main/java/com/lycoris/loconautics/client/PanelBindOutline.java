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

public final class PanelBindOutline {
    private static final String HELD_SLOT = "loconautics:panel_bind_held";

    private static final String SHOWN_SLOT = "loconautics:panel_bind_shown";

    private static final int COLOR = 0x6886c5;

    @Nullable
    private static BlockPos shown;

    @Nullable
    private static ResourceKey<Level> shownDimension;

    private PanelBindOutline() {
    }

    public static boolean isShown(BlockPos target) {
        Level level = Minecraft.getInstance().level;
        return level != null && target.equals(shown) && level.dimension().equals(shownDimension);
    }

    public static boolean toggle(BlockPos target) {
        Level level = Minecraft.getInstance().level;
        if (level == null || isShown(target)) {
            shown = null;
            return false;
        }
        shown = target;
        shownDimension = level.dimension();
        return true;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            shown = null;
            return;
        }
        BlockPos held = heldTarget(player, mc.level);
        if (held != null) outline(HELD_SLOT, held);
        if (shown != null && !shown.equals(held) && isShown(shown)) outline(SHOWN_SLOT, shown);
    }

    private static void outline(String slot, BlockPos target) {
        Outliner.getInstance().chaseAABB(slot, new AABB(target))
                .colored(COLOR)
                .withFaceTextures(AllSpecialTextures.CHECKERED, AllSpecialTextures.HIGHLIGHT_CHECKERED)
                .lineWidth(1 / 16f);
    }

    @Nullable
    private static BlockPos heldTarget(LocalPlayer player, Level level) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof PanelBlockItem item) || PanelBlockItem.boundElsewhere(stack, level)) continue;
            BlockPos target = item.boundTarget(stack);
            if (target != null) return target;
        }
        return null;
    }
}
