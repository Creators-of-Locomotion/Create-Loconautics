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

    List<PanelTarget> links();

    int signal(Level level);

    @Override
    default List<PanelTarget> targets() {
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
        List<PanelTarget> gone = new ArrayList<>();
        for (PanelTarget link : links()) {
            if (!driveLink(panel, slot, level, link, signal)) gone.add(link);
        }
        if (gone.isEmpty()) return;
        panel.replacePart(slot, withTargets(links().stream().filter(link -> !gone.contains(link)).toList()));
    }

    private boolean driveLink(PanelBlockEntity panel, QuadrantSlot slot, Level level, PanelTarget link, int signal) {
        BlockPos pos = link.pos();
        if (!level.isLoaded(pos)) return true;
        if (link.slot() != null && link.gone(level)) {
            release(level, link);
            return false;
        }
        SmallEngineBlockEntity engine = SmallEngineBlockEntity.resolve(level, pos);
        if (engine != null) {
            engine.driveFromPanel(panel.outputSignal(slot, engineSignal(signal)));
            return true;
        }
        if (level.getBlockEntity(pos) instanceof TransmissionBlockEntity transmission) {
            driveTransmission(transmission, panel.outputSignal(slot, signal));
            return true;
        }
        RedstoneTarget target = RedstoneTargets.of(level.getBlockState(pos));
        if (target != null && level instanceof ServerLevel server) {
            float bid = panel.outputSignal(slot, signal);
            int driven = Math.round(level.getBlockEntity(pos) instanceof PanelDriven drivenBlock
                    ? drivenBlock.drive(bid) : PanelDriveBus.report(level, link, bid));
            PanelSignals.set(server, link, target.level(driven));
            return true;
        }
        if (!PanelLink.stillThere(level, pos)) {
            PanelDriveBus.release(level, link);
            PanelSignals.release(level, link);
            return false;
        }
        float driven = PanelDriveBus.report(level, link, panel.outputSignal(slot, signal));
        if (level.getBlockEntity(pos) instanceof RedstoneLinkBlockEntity receiver) {
            receiver.setSignal(Math.round(driven));
        }
        PanelLink.set(level, pos, true);
        return true;
    }

    @Override
    default void onRemoved(PanelBlockEntity panel) {
        Level level = panel.getLevel();
        if (level == null) return;
        links().forEach(link -> release(level, link));
    }

    private static void release(Level level, PanelTarget link) {
        PanelDriveBus.release(level, link);
        PanelSignals.release(level, link);
        BlockPos pos = link.pos();
        if (!level.isLoaded(pos)) return;
        if (level.getBlockEntity(pos) instanceof RedstoneLinkBlockEntity receiver) receiver.setSignal(0);
        PanelLink.set(level, pos, false);
    }
}
