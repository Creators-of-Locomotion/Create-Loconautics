package com.lycoris.loconautics.foundation.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

// client only
@OnlyIn(Dist.CLIENT)
public final class BubblePanel {
    public static final int BORDER = 7;
    public static final int SLOT = 18;
    public static final int ARROW_HEIGHT = 8;

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("create", "textures/gui/player_inventory.png");
    private static final int SOURCE_W = 176;
    private static final int SOURCE_H = 100;
    private static final int FILL = 0xFFC6C6C6;

    private BubblePanel() {
    }

    public static void panel(GuiGraphics graphics, int x, int y, int width, int height) {
        int right = x + width - BORDER;
        int bottom = y + height - BORDER;
        int innerW = width - 2 * BORDER;
        int innerH = height - 2 * BORDER;
        graphics.fill(x + BORDER, y + BORDER, right, bottom, FILL);
        graphics.blit(TEXTURE, x, y, 0, 0, BORDER, BORDER);
        graphics.blit(TEXTURE, right, y, SOURCE_W - BORDER, 0, BORDER, BORDER);
        graphics.blit(TEXTURE, x, bottom, 0, SOURCE_H - BORDER, BORDER, BORDER);
        graphics.blit(TEXTURE, right, bottom, SOURCE_W - BORDER, SOURCE_H - BORDER, BORDER, BORDER);
        graphics.blit(TEXTURE, x + BORDER, y, innerW, BORDER, 80, 0, 8, BORDER, 256, 256);
        graphics.blit(TEXTURE, x + BORDER, bottom, innerW, BORDER, 80, SOURCE_H - BORDER, 8, BORDER, 256, 256);
        graphics.blit(TEXTURE, x, y + BORDER, BORDER, innerH, 0, 8, BORDER, 8, 256, 256);
        graphics.blit(TEXTURE, right, y + BORDER, BORDER, innerH, SOURCE_W - BORDER, 8, BORDER, 8, 256, 256);
    }

    public static void arrowDown(GuiGraphics graphics, int centerX, int bottom) {
        graphics.blit(TEXTURE, centerX - 8, bottom - 4, 44, 96, 16, 12);
    }

    public static void arrowUp(GuiGraphics graphics, int centerX, int top) {
        for (int row = 0; row < ARROW_HEIGHT; row++) {
            int y = top - ARROW_HEIGHT + row;
            int half = row + 1;
            graphics.fill(centerX - half, y, centerX + half, y + 1, 0xFF000000);
            if (half > 1) graphics.fill(centerX - half + 1, y, centerX + half - 1, y + 1, 0xFFFFFFFF);
            if (half > 3) graphics.fill(centerX - half + 3, y, centerX + half - 3, y + 1, FILL);
        }
        graphics.fill(centerX - 9, top, centerX + 9, top + 1, 0xFFFFFFFF);
        for (int row = 0; row < 3; row++) {
            graphics.fill(centerX - 7 + row, top + row, centerX + 7 - row, top + row + 1, FILL);
        }
    }

    public static void slot(GuiGraphics graphics, int x, int y) {
        graphics.blit(TEXTURE, x, y, BORDER, 17, SLOT, SLOT);
    }
}
