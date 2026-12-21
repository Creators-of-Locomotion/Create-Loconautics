package com.lycoris.loconautics.content.block.boltedcasing;

import com.lycoris.loconautics.common.DyedBlock;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.encasing.CasingBlock;
import com.simibubi.create.content.fluids.pipes.EncasedPipeBlock;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedCogwheelBlock;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedShaftBlock;
import net.createmod.catnip.data.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class BoltedCasingBlock extends CasingBlock implements DyedBlock {
    private final String colorName;
    @Nullable
    private final DyeColor color;

    public BoltedCasingBlock(Properties properties, String colorName, @Nullable DyeColor color) {
        super(properties);
        this.colorName = colorName;
        this.color = color;
    }

    @Override
    public DyeColor getColor() {
        return color;
    }

    @Override
    public BlockState paintedState(BlockState state, DyeColor dyed) {
        return BoltedCasings.VARIANTS.get(dyed.getSerializedName()).casing().get().defaultBlockState();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.mayBuild()) {
            return ItemInteractionResult.FAIL;
        }
        ItemInteractionResult painted = paint(stack, state, level, pos, player);
        if (painted != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) {
            return painted;
        }
        BlockState encased = encasedFor(stack, Direction.getNearest(player.getLookAngle()).getAxis());
        if (encased == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        level.setBlockAndUpdate(pos, encased);
        if (!player.isCreative()) {
            stack.shrink(1);
        }
        SoundType sound = encased.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS,
                (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
        return ItemInteractionResult.SUCCESS;
    }

    @Nullable
    private BlockState encasedFor(ItemStack stack, Axis axis) {
        BoltedCasings.Variant variant = BoltedCasings.VARIANTS.get(colorName);
        if (AllBlocks.SHAFT.isIn(stack)) {
            return variant.shaft().get().defaultBlockState().setValue(EncasedShaftBlock.AXIS, axis);
        }
        if (AllBlocks.COGWHEEL.isIn(stack)) {
            return variant.cogwheel().get().defaultBlockState().setValue(EncasedCogwheelBlock.AXIS, axis);
        }
        if (AllBlocks.LARGE_COGWHEEL.isIn(stack)) {
            return variant.largeCogwheel().get().defaultBlockState().setValue(EncasedCogwheelBlock.AXIS, axis);
        }
        if (AllBlocks.FLUID_PIPE.isIn(stack)) {
            BlockState pipe = variant.pipe().get().defaultBlockState();
            for (Direction side : Iterate.directionsInAxis(axis)) {
                pipe = pipe.setValue(EncasedPipeBlock.FACING_TO_PROPERTY_MAP.get(side), true);
            }
            return pipe;
        }
        return null;
    }
}
