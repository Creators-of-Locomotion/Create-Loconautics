package com.lycoris.loconautics.client;

import java.util.Collections;
import net.minecraft.world.level.block.state.BlockState;
import com.lycoris.loconautics.content.controls.panel.PanelTarget;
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

    private static List<PanelTarget> shownTargets = List.of();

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
        shownTargets = level.getBlockEntity(panel) instanceof PanelBlockEntity be && be.getPart(slot) != null
                ? be.getPart(slot).targets() : List.of();
        shownDimension = level.dimension();
        return true;
    }

    public static void clear() {
        shownPanel = null;
        shownSlot = null;
        shownDimension = null;
        shownTargets = List.of();
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            shownPanel = null;
            return;
        }
        showHeld(mc, player, mc.level);
        showPanel(mc.level);
    }

    private static void showHeld(Minecraft mc, LocalPlayer player, Level level) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(stack.getItem() instanceof PanelBlockItem item) || PanelBlockItem.boundElsewhere(stack, level)) continue;
            List<PanelTarget> targets = PanelBlockItem.unbroken(level, item.boundTargets(stack));
            if (targets.isEmpty()) continue;
            List<AABB> bounds = boxes(HELD_SLOT, level, targets);
            Vec3 origin = aimedOrigin(mc, level, item, stack);
            if (origin != null) links(HELD_SLOT, HELD_LINKS, origin, bounds);
            return;
        }
    }

    // read from the panel every tick, so an unbound or broken block drops out
    private static void showPanel(Level level) {
        if (shownPanel == null || !level.dimension().equals(shownDimension) || !level.isLoaded(shownPanel)) return;
        BlockState state = level.getBlockState(shownPanel);
        if (!(state.getBlock() instanceof PanelHost host)
                || !(level.getBlockEntity(shownPanel) instanceof PanelBlockEntity panel)) {
            shownPanel = null;
            return;
        }
        PanelPart part = shownPart(panel);
        List<PanelTarget> targets = part == null ? List.of() : PanelBlockItem.unbroken(level, part.targets());
        if (targets.isEmpty()) {
            shownPanel = null;
            return;
        }
        shownTargets = part.targets();
        links(SHOWN_SLOT, SHOWN_LINKS,
                host.partCenter(part.type(), state, shownPanel, shownSlot, panel.isCentered()),
                boxes(SHOWN_SLOT, level, targets));
    }

    // a centered part moves over when a second one joins it, so it is found again by what it drives
    @Nullable
    private static PanelPart shownPart(PanelBlockEntity panel) {
        PanelPart held = panel.getPart(shownSlot);
        if (held != null && !Collections.disjoint(held.targets(), shownTargets)) return held;
        for (QuadrantSlot slot : panel.slots()) {
            PanelPart part = panel.getPart(slot);
            if (part != null && part.targets().equals(shownTargets)) {
                shownSlot = slot;
                return part;
            }
        }
        return null;
    }

    private static List<AABB> boxes(String slot, Level level, List<PanelTarget> targets) {
        List<AABB> bounds = targets.stream().map(target -> target.bounds(level)).toList();
        for (int i = 0; i < bounds.size(); i++) {
            Outliner.getInstance().chaseAABB(slot + i, bounds.get(i))
                    .colored(PanelLinkOutline.pulse())
                    .withFaceTextures(AllSpecialTextures.CHECKERED, AllSpecialTextures.HIGHLIGHT_CHECKERED)
                    .lineWidth(LINE_WIDTH);
        }
        return bounds;
    }

    private static void links(String slot, PanelLinkOutline outline, Vec3 from, List<AABB> targets) {
        outline.set(from, targets);
        Outliner.getInstance().showOutline(slot, outline).lineWidth(LINE_WIDTH / 2);
    }

    @Nullable
    private static Vec3 aimedOrigin(Minecraft mc, Level level, PanelBlockItem item, ItemStack stack) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !(level.getBlockEntity(hit.getBlockPos()) instanceof PanelBlockEntity panel)) {
            return null;
        }
        return item.previewOrigin(stack, panel, hit.getBlockPos(), level.getBlockState(hit.getBlockPos()),
                hit.getLocation());
    }
}
