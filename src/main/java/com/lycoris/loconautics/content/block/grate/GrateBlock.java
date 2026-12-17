package com.lycoris.loconautics.content.block.grate;

import com.lycoris.loconautics.common.DyedBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class GrateBlock extends Block implements DyedBlock {
    public static final EnumProperty<GrateWrap> WRAP = EnumProperty.create("wrap", GrateWrap.class);

    private final String type;
    @Nullable
    private final DyeColor color;

    public GrateBlock(Properties properties, String type, @Nullable DyeColor color) {
        super(properties);
        this.type = type;
        this.color = color;
        registerDefaultState(defaultBlockState().setValue(WRAP, GrateWrap.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WRAP);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new GrateBlock(properties, type, color));
    }

    @Override
    public DyeColor getColor() {
        return color;
    }

    @Override
    public BlockState paintedState(BlockState state, DyeColor dyed) {
        return Grates.VARIANTS.get(type).get(dyed.getSerializedName()).block().get().defaultBlockState()
                .setValue(WRAP, state.getValue(WRAP));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.mayBuild()) {
            return ItemInteractionResult.FAIL;
        }
        return paint(stack, state, level, pos, player);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction direction) {
        return adjacentState.is(this) || super.skipRendering(state, adjacentState, direction);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }
}
