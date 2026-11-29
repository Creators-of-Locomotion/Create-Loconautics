package com.lycoris.loconautics.content.hatch;

import com.lycoris.loconautics.content.boiler.BoilerAttach;
import com.lycoris.loconautics.content.boiler.slant.SlantFrame;
import com.lycoris.loconautics.content.boiler.slant.SlantSide;
import com.lycoris.loconautics.client.LoconauticsPartialModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

public class NozzleSocketRenderer extends SafeBlockEntityRenderer<NozzleSocketBlockEntity> {

    private static final float OPEN_DEGREES = 105.0f;

    public NozzleSocketRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static PartialModel baseModel(NozzleSocketBlockEntity be, String color) {
        boolean powered = be.getLevel() != null && be.getLevel().hasNeighborSignal(be.getBlockPos());
        return (powered ? LoconauticsPartialModels.SOCKET_BASES_POWERED : LoconauticsPartialModels.SOCKET_BASES)
                .get(color);
    }

    @Override
    protected void renderSafe(NozzleSocketBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        float angle = ease(be.lid.getValue(partialTicks)) * OPEN_DEGREES;
        Direction facing = be.getBlockState().getValue(NozzleSocketBlock.FACING);

        ms.pushPose();
        SlantSide slant = be.getBlockState().getValue(SlantSide.SLANT);
        if (slant.isSlanted()) ms.mulPose(SlantFrame.of(slant).partToMount());
        ms.translate(0.0, BoilerAttach.lift(be.getBlockState()), 0.0);
        if (be.getBlockState().getValue(NozzleSocketBlock.RAISED)) {
            Direction dome = facing.getOpposite();
            ms.translate(dome.getStepX() * NozzleSocketBlock.BARREL_BULGE,
                    dome.getStepY() * NozzleSocketBlock.BARREL_BULGE,
                    dome.getStepZ() * NozzleSocketBlock.BARREL_BULGE);
        }

        String color = ((NozzleSocketBlock) be.getBlockState().getBlock()).colorName();
        SuperByteBuffer base = CachedBuffers.partial(baseModel(be, color), be.getBlockState());
        orient(base, facing);
        base.light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));

        SuperByteBuffer lid = CachedBuffers.partial(LoconauticsPartialModels.SOCKET_LIDS.get(color), be.getBlockState());
        orient(lid, facing);
        int hinge = be.getBlockState().getValue(NozzleSocketBlock.LID_HINGE);
        float hingeDeg = hinge * 90.0f + (facing == Direction.SOUTH ? 180.0f : 0.0f);
        if (hingeDeg != 0) {
            lid.center().rotateYDegrees(hingeDeg).uncenter();
        }
        lid.translate(0, 4 / 16f, 13 / 16f)
                .rotateXDegrees(angle)
                .translate(0, -4 / 16f, -13 / 16f);
        lid.light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        ms.popPose();
    }

    private static void orient(SuperByteBuffer buf, Direction facing) {
        buf.center();
        switch (facing) {
            case UP -> buf.rotateXDegrees(180);
            case NORTH -> buf.rotateXDegrees(90);
            case SOUTH -> buf.rotateXDegrees(270);
            case WEST -> buf.rotateYDegrees(90).rotateXDegrees(90);
            case EAST -> buf.rotateYDegrees(270).rotateXDegrees(90);
            default -> { }
        }
        buf.uncenter();
    }

    private static float ease(float t) {
        return t < 0.5f ? 2 * t * t : 1 - 2 * (1 - t) * (1 - t);
    }
}
