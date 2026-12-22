package com.lycoris.loconautics.client;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.config.LoconauticsConfig;
import com.lycoris.loconautics.content.copycatlight.CopycatLightItem;
import com.lycoris.loconautics.content.headlight.HeadlightBlockItem;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.config.ui.ConfigScreen;
import net.createmod.catnip.config.ui.SubMenuConfigScreen;
import net.createmod.catnip.gui.ScreenOpener;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

public final class HeadlightConfigureHint {
    private static final String HOLD_KEY = LoconauticsConstants.MOD_ID + ".tooltip.hold_to_configure";
    private static final String CTRL_KEY = LoconauticsConstants.MOD_ID + ".key.ctrl";
    private static final String SECTION = "headlights";
    private static final LerpedFloat PROGRESS = LerpedFloat.linear().startWithValue(0);
    private static boolean hovered;

    private HeadlightConfigureHint() {
    }

    public static void onTooltip(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof HeadlightBlockItem || event.getItemStack().getItem() instanceof CopycatLightItem)
                || event.getEntity() == null || Minecraft.getInstance().screen == null) {
            return;
        }
        hovered = true;
        List<Component> lines = event.getToolTip();
        lines.add(Math.min(1, lines.size()), bar(PROGRESS.getValue(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true))));
    }

    public static void tick() {
        Screen screen = Minecraft.getInstance().screen;
        float value = PROGRESS.getValue();
        if (!hovered || screen == null || !Screen.hasControlDown()) {
            PROGRESS.setValue(hovered ? Math.max(0, value - 0.05f) : 0);
        } else if (value < 1) {
            PROGRESS.setValue(Math.min(1, value + Math.max(0.25f, value) * 0.25f));
        } else {
            PROGRESS.startWithValue(0);
            open(screen);
        }
        hovered = false;
    }

    private static void open(Screen parent) {
        UnmodifiableConfig section = LoconauticsConfig.CLIENT_SPEC.getValues().get(SECTION);
        ConfigScreen.modID = LoconauticsConstants.MOD_ID;
        ScreenOpener.open(new SubMenuConfigScreen(parent,
                Component.translatable(LoconauticsConstants.MOD_ID + ".configuration." + SECTION).getString(),
                ModConfig.Type.CLIENT, LoconauticsConfig.CLIENT_SPEC, section));
    }

    private static Component bar(float progress) {
        MutableComponent hint = Component.translatable(HOLD_KEY,
                        Component.translatable(CTRL_KEY).withStyle(ChatFormatting.GRAY))
                .withStyle(ChatFormatting.DARK_GRAY);
        if (progress <= 0) return hint;
        Font font = Minecraft.getInstance().font;
        int total = font.width(hint) / font.width("|");
        int filled = Math.min(total, (int) (progress * total));
        return Component.literal("|".repeat(filled)).withStyle(ChatFormatting.GRAY)
                .append(Component.literal("|".repeat(total - filled)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
