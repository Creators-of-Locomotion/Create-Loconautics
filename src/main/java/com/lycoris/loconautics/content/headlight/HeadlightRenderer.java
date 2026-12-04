package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.client.HeadlightPartials;
import com.lycoris.loconautics.common.light.LightSettings;
import com.lycoris.loconautics.content.quadrant.QuadrantFrame;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class HeadlightRenderer implements BlockEntityRenderer<HeadlightBlockEntity> {
    private static final float MAX_POWER = 15.0f;

    private static final int OFF_RGB = 0x74767A;

    public HeadlightRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(HeadlightBlockEntity light, float partialTick, PoseStack ms, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        BlockState state = light.getBlockState();
        HeadlightBlock block = (HeadlightBlock) state.getBlock();
        Level level = light.getLevel();
        int power = level == null ? 0 : level.getBestNeighborSignal(light.getBlockPos());
        for (QuadrantSlot slot : light.slots()) {
            HeadlightPart part = light.getPart(slot);
            if (part == null) continue;
            ms.pushPose();
            QuadrantFrame.place(ms, state);
            ms.translate(light.offsetX(slot) / 16f, 0, light.offsetZ(slot) / 16f);
            LightSettings settings = part.light();
            drawBody(HeadlightPartials.body(block.type(), block.color()), state, ms, buffers, packedLight);
            drawLens(HeadlightPartials.lens(block.type()), state, ms, buffers, packedLight,
                    settings.on() ? power : 0, HeadlightLensColors.beam(part.lens()));
            ms.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(HeadlightBlockEntity light) {
        return new AABB(light.getBlockPos()).inflate(LightSettings.MAX_RANGE);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    private static void drawBody(PartialModel model, BlockState state, PoseStack ms, MultiBufferSource buffers,
                                 int packedLight) {
        CachedBuffers.partial(model, state)
                .light(packedLight)
                .renderInto(ms, buffers.getBuffer(RenderType.cutout()));
    }

    private static void drawLens(PartialModel model, BlockState state, PoseStack ms, MultiBufferSource buffers,
                                 int packedLight, int power, int lit) {
        float share = power / MAX_POWER;
        int block = Math.max(LightTexture.block(packedLight), power);
        int sky = Math.max(LightTexture.sky(packedLight), power);
        CachedBuffers.partial(model, state)
                .light(LightTexture.pack(block, sky))
                .color(channel(OFF_RGB, lit, share, 16), channel(OFF_RGB, lit, share, 8),
                        channel(OFF_RGB, lit, share, 0), 255)
                .renderInto(ms, buffers.getBuffer(RenderType.cutout()));
    }

    private static int channel(int off, int on, float share, int shift) {
        return Math.round(Mth.lerp(share, off >> shift & 0xFF, on >> shift & 0xFF));
    }
}
