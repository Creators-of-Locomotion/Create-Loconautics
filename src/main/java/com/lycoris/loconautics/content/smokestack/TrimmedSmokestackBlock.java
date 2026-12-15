package com.lycoris.loconautics.content.smokestack;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

public class TrimmedSmokestackBlock extends SmokestackBlock {
    public static final EnumProperty<StackTrim> TRIM = EnumProperty.create("trim", StackTrim.class);

    public TrimmedSmokestackBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TRIM, StackTrim.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TRIM);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockPos clicked = context.replacingClickedOnBlock() ? pos : pos.relative(face.getOpposite());
        int limit = 2 * maxHeight();
        if (SmokestackNetwork.members(level, clicked).size() >= limit
                || SmokestackNetwork.members(level, pos.below()).size() >= limit) {
            return null;
        }
        SmokestackSegmentBlock segment = SmokestackSegmentBlock.of(this);
        if (face.getAxis().isHorizontal() && !segment.isFlat() && level.getBlockState(clicked).is(segment)) {
            return segment.computeState(level, pos, segment.defaultBlockState());
        }
        return super.getStateForPlacement(context);
    }

    BlockState asSegment(BlockState fitted, LevelReader level, BlockPos pos) {
        SmokestackSegmentBlock segment = SmokestackSegmentBlock.of(this);
        BlockState below = level.getBlockState(pos.below());
        if (!(below.getBlock() instanceof SmokestackBlock || below.is(segment))
                || !segment.connects(level, pos, Direction.UP)) {
            return fitted;
        }
        return segment.computeState(level, pos, segment.defaultBlockState().setValue(TRIM, fitted.getValue(TRIM)));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        StackTrim trim = StackTrim.of(stack);
        if (trim == null || !player.mayBuild()) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        return applyTrim(stack, trim, level, pos, player);
    }

    static ItemInteractionResult applyTrim(ItemStack stack, StackTrim trim, Level level, BlockPos pos, Player player) {
        List<BlockPos> changed = new ArrayList<>();
        for (BlockPos at : column(level, pos)) {
            BlockState old = level.getBlockState(at);
            if (old.hasProperty(TRIM) && old.getValue(TRIM) != trim) {
                changed.add(at);
            }
        }
        if (changed.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            int count = player.isCreative() ? changed.size() : Math.min(changed.size(), stack.getCount());
            for (BlockPos at : changed.subList(0, count)) {
                BlockState old = level.getBlockState(at);
                ItemStack back = old.getValue(TRIM).refund();
                level.setBlock(at, old.setValue(TRIM, trim), Block.UPDATE_ALL);
                if (!player.isCreative() && !back.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(back);
                }
            }
            if (!player.isCreative()) {
                stack.shrink(count);
            }
            level.playSound(null, pos, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (state.getValue(TRIM) == StackTrim.NONE) {
            return super.onWrenched(state, context);
        }
        return stripTrim(context);
    }

    static InteractionResult stripTrim(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (!level.isClientSide) {
            for (BlockPos at : column(level, pos)) {
                BlockState old = level.getBlockState(at);
                if (!old.hasProperty(TRIM) || old.getValue(TRIM) == StackTrim.NONE) {
                    continue;
                }
                ItemStack back = old.getValue(TRIM).refund();
                level.setBlock(at, old.setValue(TRIM, StackTrim.NONE), Block.UPDATE_ALL);
                if (player == null) {
                    Block.popResource(level, at, back);
                } else if (!player.isCreative()) {
                    player.getInventory().placeItemBackInInventory(back);
                }
            }
            level.playSound(null, pos, SoundEvents.COPPER_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return withTrim(super.getCloneItemStack(level, pos, state), state.getValue(TRIM));
    }

    public static ItemStack withTrim(ItemStack stack, StackTrim trim) {
        if (trim != StackTrim.NONE) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(TRIM, trim));
        }
        return stack;
    }

    public static float trimOf(ItemStack stack) {
        StackTrim trim = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(TRIM);
        return trim == null ? 0.0F : trim.ordinal() / 3.0F;
    }
}
