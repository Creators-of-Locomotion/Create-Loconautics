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

import java.util.Arrays;

public class HeadlightBlockItem extends BlockItem {
    private final HeadlightBlock light;

    public HeadlightBlockItem(HeadlightBlock block, Properties properties) {
        super(block, properties);
        this.light = block;
    }

    public HeadlightBlock headlight() {
        return light;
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
        if (light.type().solo()) return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        HeadlightPlacement aim = HeadlightPlacement.aim(light.type(), clicked, pos, context.getClickLocation());
        if (!host.putPart(aim.key(), aim.part()) && !putInCorner(host)) return InteractionResult.FAIL;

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
            HeadlightPlacement aim = HeadlightPlacement.aim(
                    light.type(), context.getLevel().getBlockState(pos), pos, context.getClickLocation());
            host.putPart(aim.key(), aim.part());
        }
        return placed;
    }

    private boolean putInCorner(HeadlightBlockEntity host) {
        HeadlightPart corner = new HeadlightPart(null);
        return Arrays.stream(QuadrantSlot.values()).anyMatch(slot -> host.putPart(light.type().anchor(slot), corner));
    }
}
