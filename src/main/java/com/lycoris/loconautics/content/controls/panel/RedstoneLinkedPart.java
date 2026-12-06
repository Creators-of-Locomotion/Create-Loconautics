package com.lycoris.loconautics.content.controls.panel;

import java.util.List;
import java.util.ArrayList;
import com.lycoris.loconautics.content.combustion.SmallEngineBlockEntity;
import com.lycoris.loconautics.content.controls.panel.target.PanelSignals;
import com.lycoris.loconautics.content.controls.panel.target.RedstoneTarget;
import com.lycoris.loconautics.content.controls.panel.target.RedstoneTargets;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.transmission.TransmissionBlockEntity;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public interface RedstoneLinkedPart extends PanelPart {

    int MAX_SIGNAL = 15;

    List<BlockPos> links();

    RedstoneLinkedPart withLinks(List<BlockPos> links);

    int signal(Level level);

    @Override
    default List<BlockPos> targets() {
        return links();
    }

    @Override
    default float lightLevel(PanelBlockEntity panel, QuadrantSlot slot) {
        return panel.outputSignal(slot, signal(panel.getLevel())) / (float) MAX_SIGNAL;
    }

    default boolean connected(PanelBlockEntity panel) {
        return !links().isEmpty() || panel.hasLinkFrequency(this);
    }

    default int engineSignal(int signal) {
        return signal;
    }

    default void driveTransmission(TransmissionBlockEntity transmission, int signal) {
        transmission.driveSpeedFromPanel(signal);
    }

    default void driveLinks(PanelBlockEntity panel, QuadrantSlot slot, Level level, int signal) {
        List<BlockPos> gone = new ArrayList<>();
        for (BlockPos link : links()) {
            if (!driveLink(panel, slot, level, link, signal)) gone.add(link);
        }
        if (gone.isEmpty()) return;
        panel.replacePart(slot, withLinks(links().stream().filter(link -> !gone.contains(link)).toList()));
    }

    private boolean driveLink(PanelBlockEntity panel, QuadrantSlot slot, Level level, BlockPos link, int signal) {
        if (!level.isLoaded(link)) return true;
        SmallEngineBlockEntity engine = SmallEngineBlockEntity.resolve(level, link);
        if (engine != null) {
            engine.driveFromPanel(panel.outputSignal(slot, engineSignal(signal)));
            return true;
        }
        if (level.getBlockEntity(link) instanceof TransmissionBlockEntity transmission) {
            driveTransmission(transmission, panel.outputSignal(slot, signal));
            return true;
        }
        RedstoneTarget target = RedstoneTargets.of(level.getBlockState(link));
        if (target != null && level instanceof ServerLevel server) {
            int driven = Math.round(PanelDriveBus.report(level, link, panel.outputSignal(slot, signal)));
            PanelSignals.set(server, link, target.level(driven));
            return true;
        }
        if (!PanelLink.stillThere(level, link)) {
            PanelDriveBus.release(level, link);
            PanelSignals.release(level, link);
            return false;
        }
        float driven = PanelDriveBus.report(level, link, panel.outputSignal(slot, signal));
        if (level.getBlockEntity(link) instanceof RedstoneLinkBlockEntity receiver) {
            receiver.setSignal(Math.round(driven));
        }
        PanelLink.set(level, link, true);
        return true;
    }

    @Override
    default void onRemoved(PanelBlockEntity panel) {
        Level level = panel.getLevel();
        if (level == null) return;
        links().forEach(link -> release(level, link));
    }

    private static void release(Level level, BlockPos link) {
        PanelDriveBus.release(level, link);
        PanelSignals.release(level, link);
        if (!level.isLoaded(link)) return;
        if (level.getBlockEntity(link) instanceof RedstoneLinkBlockEntity receiver) receiver.setSignal(0);
        PanelLink.set(level, link, false);
    }
}
