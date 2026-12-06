package com.lycoris.loconautics.content.controls.panel;

import net.minecraft.world.phys.Vec3;
import com.lycoris.loconautics.content.quadrant.QuadrantBlock;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.simibubi.create.api.schematic.requirement.SpecialBlockItemRequirement;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class PanelBlock extends QuadrantBlock
        implements IWrenchable, PanelHost, BlockSubLevelAssemblyListener, SpecialBlockItemRequirement {
    public static final double[] FLAT_SLOT_BOX = {1, 0, 1, 7, 2, 7};

    private static final VoxelShape[][][] FLAT_SHAPES = buildShapes(FLAT_SLOT_BOX);

    protected PanelBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    protected static PanelBlockEntity panelAt(BlockGetter level, BlockPos pos) {
        return PanelHost.panelAt(level, pos);
    }

    @Override
    public void afterMove(ServerLevel originLevel, ServerLevel resultingLevel, BlockState newState,
                          BlockPos oldPos, BlockPos newPos) {
        if (resultingLevel.getBlockEntity(newPos) instanceof PanelBlockEntity panel) {
            panel.onAssembled(newPos.subtract(oldPos));
        }
    }

    @Override
    public ItemRequirement getRequiredItems(BlockState state, @Nullable BlockEntity blockEntity) {
        if (blockEntity instanceof PanelBlockEntity panel && panel.partCount() > 0) return ItemRequirement.NONE;
        return new ItemRequirement(ItemRequirement.ItemUseType.CONSUME, asItem());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        ItemInteractionResult result = configureTargetedPart(stack, state, level, pos, player, hit);
        if (result != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) return result;
        result = labelTargetedPart(stack, state, level, pos, player, hit);
        if (result != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) return result;
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        return useTargetedPart(state, level, pos, player, hit);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level,
                                       BlockPos pos, Player player) {
        ItemStack stack = targetedPartStack(state, target, level, pos, player);
        return stack.isEmpty() ? super.getCloneItemStack(state, target, level, pos, player) : stack;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        if (takeTargetedPartOnBreak(state, level, pos, player)) return false;
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        return IWrenchable.super.onWrenched(state, context);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return takeTargetedPartWithWrench(state, context);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = PanelHost.partDrops(params);
        return drops == null ? super.getDrops(state, params) : drops;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            PanelBlockEntity panel = panelAt(level, pos);
            if (panel != null) panel.releaseParts();
        }
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Vec3 partCenter(PanelPartType type, BlockState state, BlockPos pos, QuadrantSlot slot, boolean centered) {
        VoxelShape[][][] shapes = centered ? type.centeredShapes() : type.shapes();
        return shapes[state.getValue(FACE).ordinal()][yawIndex(state.getValue(FACING))][slot.ordinal()]
                .bounds().getCenter().add(Vec3.atLowerCornerOf(pos));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        AttachFace face = state.getValue(FACE);
        int facingIndex = yawIndex(state.getValue(FACING));
        PanelBlockEntity panel = panelAt(level, pos);
        VoxelShape shape = null;
        for (QuadrantSlot slot : QuadrantSlot.values()) {
            if (!state.getValue(slot.property())) continue;
            PanelPart held = panel == null ? null : panel.getPart(slot);
            boolean centered = panel != null && panel.isCentered();
            VoxelShape[][][] shapes = held == null ? FLAT_SHAPES
                    : centered ? held.type().centeredShapes() : held.type().shapes();
            VoxelShape part = shapes[face.ordinal()][facingIndex][slot.ordinal()];
            shape = shape == null ? part : Shapes.or(shape, part);
        }
        return shape != null ? shape : fullShape(state);
    }
}
