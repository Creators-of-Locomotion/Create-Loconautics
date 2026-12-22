package com.lycoris.loconautics.client;

import com.lycoris.loconautics.content.headlight.HeadlightAlign;
import com.lycoris.loconautics.content.headlight.HeadlightBlock;
import com.lycoris.loconautics.content.headlight.HeadlightBlockEntity;
import com.lycoris.loconautics.content.headlight.HeadlightBlockItem;
import com.lycoris.loconautics.content.headlight.HeadlightPlacement;
import com.lycoris.loconautics.content.headlight.HeadlightType;
import com.lycoris.loconautics.content.quadrant.QuadrantBlock;
import com.lycoris.loconautics.content.quadrant.QuadrantFrame;
import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class HeadlightGhost {
    private static final int ALPHA = 110;

    private HeadlightGhost() {}

    public static void render(PoseStack ms, MultiBufferSource buffers, Vec3 camera) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        InteractionHand hand = InteractionHand.MAIN_HAND;
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof HeadlightBlockItem item)) return;
        HeadlightBlock block = item.headlight();
        HeadlightType type = block.type();

        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() != block) {
            Direction face = hit.getDirection();
            BlockState mounted = level.getBlockState(pos.relative(face));
            if (mounted.getBlock() == block && QuadrantBlock.mountedOn(mounted, face)) {
                pos = pos.relative(face);
                state = mounted;
            } else {
                BlockPlaceContext context = new BlockPlaceContext(player, hand, stack, hit);
                if (!context.canPlace()) return;
                BlockState placed = block.getStateForPlacement(context);
                if (placed == null) return;
                pos = context.getClickedPos();
                state = placed;
            }
        }
        if (type.solo() && state.getBlock() == block && level.getBlockEntity(pos) instanceof HeadlightBlockEntity) {
            return;
        }

        HeadlightPlacement aim = HeadlightPlacement.aim(type, state, pos, hit.getLocation());
        if (level.getBlockEntity(pos) instanceof HeadlightBlockEntity host && !host.fits(aim.key(), aim.part())) {
            return;
        }

        HeadlightAlign align = aim.align();
        float x = align.centersX ? (float) QuadrantBlock.CENTER_OFFSET : aim.key().modelX;
        float z = align.centersZ ? (float) type.centerZ() : aim.key().modelZ;
        int light = LightTexture.FULL_BRIGHT;
        ms.pushPose();
        ms.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
        QuadrantFrame.place(ms, state);
        ms.translate(x / 16f, 0, z / 16f);
        var buffer = buffers.getBuffer(RenderType.translucent());
        CachedBuffers.partial(HeadlightPartials.body(type, block.color()), state)
                .light(light).color(255, 255, 255, ALPHA).renderInto(ms, buffer);
        CachedBuffers.partial(HeadlightPartials.lens(type), state)
                .light(light).color(255, 240, 160, ALPHA).renderInto(ms, buffer);
        ms.popPose();
    }
}
