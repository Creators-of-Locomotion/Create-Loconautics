package com.lycoris.loconautics.foundation.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;
import java.util.function.IntConsumer;

// client only
@OnlyIn(Dist.CLIENT)
public final class BubbleMenu {
    private static final int MAX_COLUMNS = 7;
    private static final int SLACK = 3;
    // lifts vanilla tooltips over the bubble items
    public static final int TOOLTIP_LIFT = 300;

    private final int anchorX;
    private final int anchorY;
    private final int columns;
    private final List<ItemStack> entries;
    private final Rect2i area;
    private Rect2i leaving;

    public BubbleMenu(int anchorX, int anchorY, List<ItemStack> entries) {
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.entries = entries;
        columns = Math.max(1, Math.min(MAX_COLUMNS, entries.size()));
        int width = columns * BubblePanel.SLOT + 2 * BubblePanel.BORDER;
        int height = Mth.positiveCeilDiv(entries.size(), columns) * BubblePanel.SLOT + 2 * BubblePanel.BORDER;
        int below = anchorY + 16 + BubblePanel.ARROW_HEIGHT;
        int above = anchorY - BubblePanel.ARROW_HEIGHT - 2 - height;
        boolean fits = below + height <= Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int y = fits || above < 0 ? below : above;
        int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int x = Mth.clamp(anchorX + 8 - width / 2, 0, Math.max(0, screenWidth - width));
        area = new Rect2i(x, y, width, height);
    }

    public BubbleMenu replacedBy(List<ItemStack> next) {
        BubbleMenu menu = new BubbleMenu(anchorX, anchorY, next);
        menu.leaving = area;
        return menu;
    }

    public Rect2i area() {
        return area;
    }

    public boolean anchoredAt(int x, int y) {
        return anchorX == x && anchorY == y;
    }

    public boolean contains(double mouseX, double mouseY) {
        return contains(area, mouseX, mouseY);
    }

    private static boolean contains(Rect2i rect, double mouseX, double mouseY) {
        return rect.contains((int) mouseX, (int) mouseY);
    }

    public int entryAt(double mouseX, double mouseY) {
        if (!contains(mouseX, mouseY)) return -1;
        int column = Math.floorDiv((int) mouseX - area.getX() - BubblePanel.BORDER, BubblePanel.SLOT);
        int row = Math.floorDiv((int) mouseY - area.getY() - BubblePanel.BORDER, BubblePanel.SLOT);
        int index = row * columns + column;
        boolean inside = column >= 0 && column < columns && row >= 0 && index < entries.size();
        return inside ? index : -1;
    }

    private boolean below() {
        return area.getY() > anchorY;
    }

    public boolean keeps(double mouseX, double mouseY) {
        if (mouseX >= anchorX - 1 && mouseX < anchorX + 17 && mouseY >= anchorY - 1 && mouseY < anchorY + 17) {
            return true;
        }
        double left = area.getX() - SLACK;
        double right = area.getX() + area.getWidth() + SLACK;
        if (mouseX >= left && mouseX < right
                && mouseY >= area.getY() - SLACK && mouseY < area.getY() + area.getHeight() + SLACK) {
            leaving = null;
            return true;
        }
        if (leaving != null && contains(leaving, mouseX, mouseY)) {
            return true;
        }
        double apexX = anchorX + 8;
        double apexY = anchorY + 8;
        double edgeY = below() ? area.getY() : area.getY() + area.getHeight();
        double along = (mouseY - apexY) / (edgeY - apexY);
        return along >= 0 && along <= 1
                && mouseX >= apexX + (left - apexX) * along && mouseX <= apexX + (right - apexX) * along;
    }

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, IntConsumer decorate) {
        int hover = entryAt(mouseX, mouseY);
        graphics.pose().pushPose();
        // above slot items and counts
        graphics.pose().translate(0, 0, 320);
        BubblePanel.panel(graphics, area.getX(), area.getY(), area.getWidth(), area.getHeight());
        if (below()) {
            BubblePanel.arrowUp(graphics, anchorX + 8, area.getY());
        } else {
            BubblePanel.arrowDown(graphics, anchorX + 8, area.getY() + area.getHeight());
        }
        for (int i = 0; i < entries.size(); i++) {
            BubblePanel.slot(graphics, entryX(i) - 1, entryY(i) - 1);
            graphics.renderItem(entries.get(i), entryX(i), entryY(i));
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            decorate.accept(i);
            graphics.pose().popPose();
            if (i == hover) AbstractContainerScreen.renderSlotHighlight(graphics, entryX(i), entryY(i), 200);
        }
        if (hover >= 0) {
            graphics.renderTooltip(font, entries.get(hover), mouseX, mouseY);
        }
        graphics.pose().popPose();
    }

    public int entryX(int index) {
        return area.getX() + BubblePanel.BORDER + 1 + index % columns * BubblePanel.SLOT;
    }

    public int entryY(int index) {
        return area.getY() + BubblePanel.BORDER + 1 + index / columns * BubblePanel.SLOT;
    }
}
