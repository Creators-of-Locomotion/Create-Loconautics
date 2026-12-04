package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.content.quadrant.QuadrantBlock;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

public class HeadlightBlockItem extends BlockItem {
    private final HeadlightBlock light;

    public HeadlightBlockItem(HeadlightBlock block, Properties properties) {
        super(block, properties);
        this.light = block;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        InteractionResult result = putPartOnHost(context);
        return result == InteractionResult.PASS ? super.useOn(context) : result;
    }

    private InteractionResult putPartOnHost(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState clicked = level.getBlockState(pos);
        if (clicked.getBlock() != light) {
            Direction face = context.getClickedFace();
            BlockPos front = pos.relative(face);
            BlockState mounted = level.getBlockState(front);
            if (mounted.getBlock() == light && QuadrantBlock.mountedOn(mounted, face)) {
                pos = front;
                clicked = mounted;
            }
        }
        if (clicked.getBlock() != light || !(level.getBlockEntity(pos) instanceof HeadlightBlockEntity host)) {
            return InteractionResult.PASS;
        }
        if (host.isFull() || light.type().solo()) return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        QuadrantSlot targeted = light.targetedSlot(pos, clicked, context.getClickLocation());
        HeadlightPart part = new HeadlightPart(null);
        QuadrantSlot free = host.firstFreeSlot(targeted, part);
        if (free == null || !host.putPart(light.type().anchor(free), part)) return InteractionResult.FAIL;

        SoundType sound = clicked.getSoundType();
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1f) / 2f, sound.getPitch() * 0.8f);
        Player player = context.getPlayer();
        if (player != null && !player.isCreative()) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        boolean placed = super.placeBlock(context, state);
        if (!placed || context.getLevel().isClientSide) return placed;
        BlockPos pos = context.getClickedPos();
        if (context.getLevel().getBlockEntity(pos) instanceof HeadlightBlockEntity host) {
            QuadrantSlot targeted = QuadrantBlock.getTargetedSlot(
                    pos, context.getLevel().getBlockState(pos), context.getClickLocation());
            BlockState current = context.getLevel().getBlockState(pos);
            boolean center = light.type().centerOnly()
                    || QuadrantBlock.aimedAtCenter(pos, current, context.getClickLocation());
            host.putPart(light.type().anchor(targeted), new HeadlightPart(null), center);
        }
        return placed;
    }
}
