package com.lycoris.loconautics.content.smokestack;

import com.lycoris.loconautics.client.LoconauticsPartialModels;
import com.lycoris.loconautics.content.boiler.BoilerAttach;
import com.lycoris.loconautics.content.boiler.slant.SlantFrame;
import com.lycoris.loconautics.content.boiler.slant.SlantShapes;
import com.lycoris.loconautics.content.boiler.slant.SlantSide;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

public class SmokestackRenderer extends SafeBlockEntityRenderer<SmokestackBlockEntity> {
    private static final String RAINCAP = "raincap_smokestack";
    private static final float OPEN_DEGREES = 42.0F;
    private static final float HINGE_Y = 12.25F / 16.0F;
    private static final float HINGE_Z = 12.0F / 16.0F;

    public SmokestackRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(SmokestackBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof TrimmedSmokestackBlock) || state.getValue(SmokestackBlock.STACKED)) return;
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (!path.endsWith(RAINCAP)) return;
        PartialModel model = LoconauticsPartialModels.RAINCAP_LIDS.get(look(path, state.getValue(TrimmedSmokestackBlock.TRIM)));
        if (model == null) return;

        ms.pushPose();
        boolean raised = state.getValue(SmokestackBlock.RAISED);
        SlantSide slant = state.getValue(SlantSide.SLANT);
        if (slant.isSlanted()) {
            ms.translate(0.0, BoilerAttach.lift(state), 0.0);
            ms.mulPose(SlantFrame.of(slant).partToMount());
            ms.translate(0.0, raised ? SlantShapes.FIRST_BASE : SlantShapes.NEXT_BASE, 0.0);
        } else {
            ms.translate(0.0, (raised ? BoilerAttach.BULGE : 0.0) + BoilerAttach.lift(state), 0.0);
        }
        SuperByteBuffer lid = CachedBuffers.partial(model, state);
        lid.translate(0.5f, HINGE_Y, HINGE_Z)
                .rotateXDegrees(be.lidOpen(partialTicks) * OPEN_DEGREES)
                .translate(-0.5f, -HINGE_Y, -HINGE_Z);
        lid.light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        ms.popPose();
    }

    private static String look(String path, StackTrim trim) {
        String color = path.length() > RAINCAP.length() ? path.substring(0, path.length() - RAINCAP.length() - 1) : "steel";
        if (trim == StackTrim.NONE) return color;
        return color.equals("steel") ? trim.getSerializedName() : color + "_" + trim.getSerializedName();
    }
}
