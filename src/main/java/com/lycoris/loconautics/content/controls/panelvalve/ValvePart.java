package com.lycoris.loconautics.content.controls.panelvalve;

import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import java.util.ArrayList;
import com.lycoris.loconautics.content.controls.panel.PanelTargets;
import com.lycoris.loconautics.content.controls.panel.PanelFrequencyMenu;
import com.lycoris.loconautics.content.boiler.BoilerBlocks;
import com.lycoris.loconautics.content.boiler.safetyvalve.SafetyValveBlockEntity;
import com.lycoris.loconautics.content.boiler.safetyvalve.SmartSafetyValveBlockEntity;
import com.lycoris.loconautics.content.boiler.steamtakeoff.SteamTakeoffBlockEntity;
import com.lycoris.loconautics.content.combustion.SmallEngineBlockEntity;
import com.lycoris.loconautics.content.combustion.SmallEngineTuning;
import com.lycoris.loconautics.content.controls.panel.PanelBlockEntity;
import com.lycoris.loconautics.content.controls.panel.PanelDriveBus;
import com.lycoris.loconautics.content.controls.panel.PanelPart;
import com.lycoris.loconautics.content.controls.panel.PanelPartType;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.foundation.LoconauticsLang;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.createmod.catnip.animation.LerpedFloat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

public record ValvePart(float degrees, List<PanelTarget> targets, int wheelColor) implements PanelPart {

    public static final float FULL_TURN = 360f;

    public static final float SNAP = 45f;

    public static final int DEFAULT_WHEEL_COLOR = 1;

    public static float wrap(float degrees) {
        float wrapped = degrees % FULL_TURN;
        return wrapped < 0 ? wrapped + FULL_TURN : wrapped;
    }

    public static float clamp(float degrees) {
        return Mth.clamp(degrees, 0f, FULL_TURN);
    }

    public static ValvePart read(CompoundTag tag) {
        return new ValvePart(clamp(tag.getFloat("Degrees")),
                PanelTargets.read(tag, "SafetyValve"),
                Mth.clamp(tag.contains("WheelColor") ? tag.getInt("WheelColor") : DEFAULT_WHEEL_COLOR,
                        0, PanelPartType.PALETTE_COLORS - 1));
    }

    public float fraction() {
        return degrees / FULL_TURN;
    }

    @Override
    public PanelPart relocated(Level level, BlockPos shift) {
        return new ValvePart(degrees, PanelPart.followMoved(level, targets, shift), wheelColor);
    }

    @Override
    public PanelPartType type() {
        return PanelPartType.VALVE;
    }

    @Override
    public void write(CompoundTag tag) {
        tag.putFloat("Degrees", degrees);
        PanelTargets.write(tag, targets);
        tag.putInt("WheelColor", wheelColor);
    }

    @Override
    public ItemStack asStack() {
        ItemStack stack = new ItemStack(BoilerBlocks.VALVE_ITEM.get());
        if (!targets.isEmpty()) stack.set(LoconauticsRegistries.VALVE_TARGET.get(), targets);
        return stack;
    }

    @Override
    public void serverTick(PanelBlockEntity panel, QuadrantSlot slot) {
        Level level = panel.getLevel();
        if (level == null) return;
        List<PanelTarget> gone = new ArrayList<>();
        for (PanelTarget bound : targets) {
            BlockPos target = bound.pos();
            if (!level.isLoaded(target)) continue;
            SmallEngineBlockEntity engine = SmallEngineBlockEntity.resolve(level, target);
            if (engine != null) {
                int step = Math.round(fraction() * SmallEngineTuning.SLOWEST_SIGNAL);
                float snapped = step * FULL_TURN / SmallEngineTuning.SLOWEST_SIGNAL;
                if (Math.abs(snapped - degrees) > 0.5f) {
                    panel.replacePart(slot, new ValvePart(snapped, targets, wheelColor));
                    return;
                }
                engine.driveFromPanel(SmallEngineTuning.SLOWEST_SIGNAL - step);
            } else if (level.getBlockEntity(target) instanceof SmartSafetyValveBlockEntity smart) {
                smart.driveFromValve(PanelDriveBus.report(level, target, fraction()));
            } else if (level.getBlockEntity(target) instanceof SafetyValveBlockEntity valve) {
                valve.setOpening(PanelDriveBus.report(level, target, fraction()));
            } else if (level.getBlockEntity(target) instanceof SteamTakeoffBlockEntity takeoff) {
                takeoff.setRegulator(PanelDriveBus.report(level, target, fraction()));
            } else {
                PanelDriveBus.release(level, target);
                gone.add(bound);
            }
        }
        if (gone.isEmpty()) return;
        panel.replacePart(slot, new ValvePart(degrees,
                targets.stream().filter(target -> !gone.contains(target)).toList(), wheelColor));
    }

    @Override
    public void onRemoved(PanelBlockEntity panel) {
        Level level = panel.getLevel();
        if (level == null) return;
        for (PanelTarget bound : targets) {
            BlockPos target = bound.pos();
            PanelDriveBus.release(level, target);
            if (!level.isLoaded(target)) continue;
            if (level.getBlockEntity(target) instanceof SafetyValveBlockEntity valve) valve.setOpening(0f);
            if (level.getBlockEntity(target) instanceof SteamTakeoffBlockEntity takeoff) takeoff.setRegulator(1f);
        }
    }

    @Override
    public InteractionResult use(PanelBlockEntity panel, QuadrantSlot slot, Player player) {
        ValveMenu.open(player, panel.getBlockPos(), slot);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult configure(PanelBlockEntity panel, QuadrantSlot slot, Player player) {
        PanelFrequencyMenu.open(player, panel.getBlockPos(), slot);
        return InteractionResult.CONSUME;
    }

    @Override
    public float animationTarget(PanelBlockEntity panel) {
        return degrees;
    }

    @Override
    public double chaseSpeed() {
        return 0.35;
    }

    @Override
    public LerpedFloat newAnimation() {
        return LerpedFloat.angular().startWithValue(degrees);
    }

    @Override
    public void addToGoggleTooltip(PanelBlockEntity panel, List<Component> tooltip) {
        LoconauticsLang.translate("gui.goggles.valve_stats").forGoggles(tooltip);
        if (targets.isEmpty()) {
            PanelPart.addDisconnected(tooltip);
            return;
        }
        Level level = panel.getLevel();
        if (level != null) {
            for (PanelTarget bound : targets) {
                BlockPos target = bound.pos();
                if (!level.isLoaded(target)) continue;
                LoconauticsLang.translate("gui.goggles.valve_linked_to",
                                level.getBlockState(target).getBlock().getName())
                        .style(ChatFormatting.GRAY).forGoggles(tooltip);
            }
        }
        LoconauticsLang.builder().text(Mth.floor(degrees) + "°")
                .style(ChatFormatting.GOLD).forGoggles(tooltip, 1);
    }
}