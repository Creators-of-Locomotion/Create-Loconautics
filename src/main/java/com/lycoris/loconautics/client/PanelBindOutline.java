package com.lycoris.loconautics.client;

import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.controls.panel.PanelPart;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelBlockItem;
import com.lycoris.loconautics.content.controls.panel.PanelHost;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class PanelBindOutline {
    private static final String HELD_SLOT = "loconautics:panel_bind_held";

    private static final String SHOWN_SLOT = "loconautics:panel_bind_shown";

    private static final float LINE_WIDTH = 1 / 16f;

    private static final PanelLinkOutline HELD_LINKS = new PanelLinkOutline();

    private static final PanelLinkOutline SHOWN_LINKS = new PanelLinkOutline();

    @Nullable
    private static BlockPos shownPanel;

    @Nullable
    private static QuadrantSlot shownSlot;

    @Nullable
    private static ResourceKey<Level> shownDimension;

    private PanelBindOutline() {
    }

    public static boolean isShown(BlockPos panel, QuadrantSlot slot) {
        Level level = Minecraft.getInstance().level;
        return level != null && panel.equals(shownPanel) && slot == shownSlot
                && level.dimension().equals(shownDimension);
    }

    public static boolean toggle(BlockPos panel, QuadrantSlot slot) {
        Level level = Minecraft.getInstance().level;
        if (level == null || isShown(panel, slot)) {
            shownPanel = null;
            return false;
        }
        shownPanel = panel;
        shownSlot = slot;
        shownDimension = level.dimension();
        return true;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            shownPanel = null;
            return;
        }
        List<BlockPos> held = heldTargets(player, mc.level);
        if (!held.isEmpty()) {
            boxes(HELD_SLOT, held);
            Vec3 aim = aimedPanel(mc, mc.level);
            if (aim != null) links(HELD_SLOT, HELD_LINKS, aim, held);
        }
        showPanel(mc.level);
    }

    // read from the panel every tick, so an unbound or broken block drops out
    private static void showPanel(Level level) {
        if (shownPanel == null || !level.dimension().equals(shownDimension) || !level.isLoaded(shownPanel)) return;
        PanelPart part = level.getBlockEntity(shownPanel) instanceof PanelBlockEntity panel
                ? panel.getPart(shownSlot) : null;
        List<BlockPos> targets = part == null ? List.of() : PanelBlockItem.unbroken(level, part.targets());
        if (targets.isEmpty()) {
            shownPanel = null;
            return;
        }
        boxes(SHOWN_SLOT, targets);
        links(SHOWN_SLOT, SHOWN_LINKS, Vec3.atCenterOf(shownPanel), targets);
    }

    private static void boxes(String slot, List<BlockPos> targets) {
        for (int i = 0; i < targets.size(); i++) {
            Outliner.getInstance().chaseAABB(slot + i, new AABB(targets.get(i)))
                    .colored(PanelLinkOutline.pulse())
                    .withFaceTextures(AllSpecialTextures.CHECKERED, AllSpecialTextures.HIGHLIGHT_CHECKERED)
                    .lineWidth(LINE_WIDTH);
        }
    }

    private static void links(String slot, PanelLinkOutline outline, Vec3 from, List<BlockPos> targets) {
        outline.set(from, targets);
        Outliner.getInstance().showOutline(slot, outline).lineWidth(LINE_WIDTH / 2);
    }

    @Nullable
    private static Vec3 aimedPanel(Minecraft mc, Level level) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof PanelHost)) {
            return null;
        }
        return hit.getLocation();
    }

    private static List<BlockPos> heldTargets(LocalPlayer player, Level level) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof PanelBlockItem item) || PanelBlockItem.boundElsewhere(stack, level)) continue;
            List<BlockPos> targets = PanelBlockItem.unbroken(level, item.boundTargets(stack));
            if (!targets.isEmpty()) return targets;
        }
        return List.of();
    }
}
