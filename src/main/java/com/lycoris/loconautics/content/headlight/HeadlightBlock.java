package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.content.quadrant.LightLinkMenu;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import com.lycoris.loconautics.content.quadrant.QuadrantBlock;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.foundation.ColorOrder;
import com.simibubi.create.foundation.block.IBE;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.world.AuxiliaryLightManager;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class HeadlightBlock extends QuadrantBlock implements IBE<HeadlightBlockEntity> {
    private final HeadlightType type;

    private final DyeColor color;

    public HeadlightBlock(Properties properties, HeadlightType type, DyeColor color) {
        super(properties);
        this.type = type;
        this.color = color;
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return simpleCodec(properties -> new HeadlightBlock(properties, type, color));
    }

    public HeadlightType type() {
        return type;
    }

    public DyeColor color() {
        return color;
    }

    @Nullable
    public static HeadlightBlockEntity headlightAt(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof HeadlightBlockEntity light ? light : null;
    }

    @Override
    public Class<HeadlightBlockEntity> getBlockEntityClass() {
        return HeadlightBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HeadlightBlockEntity> getBlockEntityType() {
        return HeadlightBlocks.HEADLIGHT_BE.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof DyeItem dye) || !ColorOrder.ORDER.contains(dye.getDyeColor())) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        HeadlightBlockEntity light = headlightAt(level, pos);
        if (light == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        QuadrantSlot key = light.partSlotAt(targetedSlot(pos, state, hit.getLocation()));
        if (key == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (light.getPart(key).lens() == dye.getDyeColor()) return ItemInteractionResult.CONSUME;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        light.setLens(key, dye.getDyeColor());
        if (!player.isCreative()) stack.shrink(1);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty() || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        HeadlightBlockEntity light = headlightAt(level, pos);
        if (light == null) return InteractionResult.PASS;
        QuadrantSlot key = light.partSlotAt(targetedSlot(pos, state, hit.getLocation()));
        if (key == null) return InteractionResult.PASS;
        if (!level.isClientSide) LightLinkMenu.open(player, light, key.ordinal());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    @Override
    public boolean hasDynamicLightEmission(BlockState state) {
        return true;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        AuxiliaryLightManager lights = level.getAuxLightManager(pos);
        return lights == null ? 0 : lights.getLightAt(pos);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level,
                                       BlockPos pos, Player player) {
        return new ItemStack(this);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        HeadlightBlockEntity light = headlightAt(level, pos);
        if (light == null || light.partCount() < 2) {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
        HitResult look = player.pick(player.blockInteractionRange() + 1, 1, false);
        QuadrantSlot key = light.partSlotAt(targetedSlot(pos, state, look.getLocation()));
        if (key == null || !light.removePart(key)) {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
        if (!level.isClientSide && !player.isCreative()) player.getInventory().placeItemBackInInventory(new ItemStack(this));
        return false;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof HeadlightBlockEntity light)
                || light.partCount() == 0) {
            return super.getDrops(state, params);
        }
        List<ItemStack> drops = new ArrayList<>();
        for (int i = 0; i < light.partCount(); i++) {
            drops.add(new ItemStack(this));
        }
        return drops;
    }

    public AABB partBounds(BlockState state, HeadlightAlign align, QuadrantSlot slot) {
        return type.shapes(align)[state.getValue(FACE).ordinal()][yawIndex(state.getValue(FACING))][slot.ordinal()]
                .bounds();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        HeadlightBlockEntity light = headlightAt(level, pos);
        if (light == null || light.partCount() == 0) return fullShape(state);
        AttachFace face = state.getValue(FACE);
        int facingIndex = yawIndex(state.getValue(FACING));
        VoxelShape shape = Shapes.empty();
        for (QuadrantSlot slot : light.slots()) {
            HeadlightPart part = light.getPart(slot);
            if (part == null) continue;
            shape = Shapes.or(shape, type.shapes(part.align())[face.ordinal()][facingIndex][slot.ordinal()]);
        }
        return type == HeadlightType.BIG ? HeadlightTilt.of(shape, face, facingIndex) : shape;
    }
}
