package com.lycoris.loconautics.content.dashboard;

import com.lycoris.loconautics.content.controls.panel.PanelRenderer;
import com.lycoris.loconautics.content.controls.panel.PanelSlot;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

public class DashboardRenderer extends PanelRenderer<DashboardBlockEntity> {

    private final ItemRenderer itemRenderer;

    public DashboardRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
        itemRenderer = context.getItemRenderer();
    }

    // items draw here even with flywheel on
    @Override
    public void render(DashboardBlockEntity board, float partialTick, PoseStack ms, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        for (PanelSlot slot : board.slots()) {
            DashboardBlockEntity.ShownItem item = board.shownItem(slot);
            if (item == null) continue;
            ms.pushPose();
            placeBoard(ms, board.getBlockState());
            ms.translate((slot.modelX + 4) / 16f, 1 / 32f, (slot.modelZ + 4) / 16f);
            ms.mulPose(Axis.XP.rotationDegrees(90));
            ms.mulPose(Axis.ZP.rotationDegrees(item.turn() * 45f));
            ms.scale(0.5f, 0.5f, 0.5f);
            itemRenderer.renderStatic(item.stack(), ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY,
                    ms, buffers, board.getLevel(), (int) board.getBlockPos().asLong());
            ms.popPose();
        }
        super.render(board, partialTick, ms, buffers, packedLight, packedOverlay);
    }

    @Override
    protected void applyPartTransform(PoseStack ms, BlockState state) {
        placeBoard(ms, state);
    }

    public static void placeBoard(PoseStack ms, BlockState state) {
        Direction facing = state.getValue(DashboardBlock.FACING);
        int yaw = ((facing.get2DDataValue() + 2) % 4) * 90;

        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(-Mth.wrapDegrees(yaw)));
        ms.translate(-0.5, -0.5, -0.5);

        ms.translate(0, DashboardBlock.BOARD_TOP, 1);
        ms.mulPose(Axis.XP.rotationDegrees(DashboardBlock.BOARD_TILT));
        ms.translate(0, 0, -DashboardBlock.BOARD_DEPTH);
    }
}
