package com.lycoris.loconautics.content.controls.panel;

import com.lycoris.loconautics.content.controls.panelbutton.ButtonPart;
import com.lycoris.loconautics.content.controls.panelbutton.ButtonPartRenderer;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockEntity.Gauge;
import com.lycoris.loconautics.content.controls.panelgauge.GaugePartRenderer;
import com.lycoris.loconautics.content.controls.panellever.LeverPart;
import com.lycoris.loconautics.content.controls.panellever.LeverPartRenderer;
import com.lycoris.loconautics.content.controls.panelswitch.SwitchPart;
import com.lycoris.loconautics.content.controls.panelswitch.SwitchPartRenderer;
import com.lycoris.loconautics.content.controls.panelvalve.ValvePart;
import com.lycoris.loconautics.content.controls.panelvalve.ValvePartRenderer;
import com.lycoris.loconautics.content.quadrant.QuadrantFrame;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

public class PanelRenderer<T extends PanelBlockEntity> implements BlockEntityRenderer<T> {

    public PanelRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(T panel, float partialTick, PoseStack ms, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        if (VisualizationManager.supportsVisualization(panel.getLevel())) return;
        BlockState state = panel.getBlockState();

        for (QuadrantSlot slot : QuadrantSlot.values()) {
            PanelPart part = panel.getPart(slot);
            if (part == null) continue;

            float animation = panel.animation(slot).getValue(partialTick);

            ms.pushPose();
            applyPartTransform(ms, state);
            float offX = panel.isCentered() ? (float) PanelBlock.CENTER_OFFSET : slot.modelX;
            float offZ = panel.isCentered() ? (float) PanelBlock.CENTER_OFFSET : slot.modelZ;
            ms.translate(offX / 16f, 0, offZ / 16f);

            switch (part) {
                case Gauge gauge -> GaugePartRenderer.render(gauge, panel, slot, animation, partialTick,
                        ms, buffers, packedLight, state);
                case ValvePart valve -> ValvePartRenderer.render(animation, ms, buffers, packedLight, state,
                        valve.wheelColor());
                case ButtonPart button -> ButtonPartRenderer.render(animation, ms, buffers, packedLight, state,
                        button.body(), button.capColor(), button.style(), button.shownOptions(), panel.bulbGlow(slot, partialTick));
                case LeverPart lever -> LeverPartRenderer.render(animation, ms, buffers, packedLight, state,
                        lever.body(), lever.knobColor(), lever.style(), lever.shownOptions(),
                        panel.bulbGlow(slot, partialTick));
                case SwitchPart flip -> SwitchPartRenderer.render(animation, ms, buffers, packedLight, state,
                        flip.body(), flip.knobColor(), flip.style(), flip.shownOptions(),
                        panel.bulbGlow(slot, partialTick));
                default -> {
                }
            }

            PanelGlass glass = part.glass();
            if (glass != null) {
                PanelGlassRenderer.render(glass, panel.glassAngle(slot), ms, buffers, packedLight, state);
            }

            ms.popPose();
        }
    }

    protected void applyPartTransform(PoseStack ms, BlockState state) {
        placePanel(ms, state);
    }

    public static void placePanel(PoseStack ms, BlockState state) {
        QuadrantFrame.place(ms, state);
    }
}
