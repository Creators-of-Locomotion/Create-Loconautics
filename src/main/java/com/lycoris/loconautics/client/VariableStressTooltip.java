package com.lycoris.loconautics.client;

import com.lycoris.loconautics.foundation.LoconauticsLang;
import com.simibubi.create.foundation.item.TooltipHelper;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.Lang;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

public final class VariableStressTooltip implements TooltipModifier {

    private final boolean capacity;
    private final String valueKey;
    private final Object[] valueArgs;
    private final String noteKey;

    public VariableStressTooltip(boolean capacity, String valueKey, String noteKey, Object... valueArgs) {
        this.capacity = capacity;
        this.valueKey = valueKey;
        this.noteKey = noteKey;
        this.valueArgs = valueArgs;
    }

    @Override
    public void modify(ItemTooltipEvent context) {
        List<Component> tooltip = context.getToolTip();
        tooltip.add(CommonComponents.EMPTY);
        Lang.builder("create")
                .translate(capacity ? "tooltip.capacityProvided" : "tooltip.stressImpact")
                .style(ChatFormatting.GRAY)
                .addTo(tooltip);
        if (valueArgs.length == 0) {
            Lang.builder("create")
                    .text(TooltipHelper.makeProgressBar(3, 0))
                    .space()
                    .add(LoconauticsLang.translate(valueKey))
                    .style(ChatFormatting.RED)
                    .addTo(tooltip);
        } else {
            MutableComponent line = Lang.builder("create")
                    .text(TooltipHelper.makeProgressBar(3, 1))
                    .space()
                    .add(LoconauticsLang.translate(valueKey, valueArgs))
                    .style(ChatFormatting.RED)
                    .component();
            if (noteKey != null) {
                line.append(CommonComponents.SPACE).append(LoconauticsLang.translate(noteKey, valueArgs)
                        .style(ChatFormatting.DARK_GRAY)
                        .component());
            }
            tooltip.add(line);
            return;
        }
        if (noteKey == null) {
            return;
        }
        tooltip.add(CommonComponents.EMPTY);
        LoconauticsLang.translate(noteKey)
                .style(ChatFormatting.DARK_GRAY)
                .addTo(tooltip);
    }
}
