package com.lycoris.loconautics.content.smokestack;

import com.lycoris.loconautics.content.boiler.BoilerAttach;
import com.lycoris.loconautics.content.boiler.slant.SlantSide;
import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public final class SmokestackPlacement implements IPlacementHelper {
    public static final int ID = PlacementHelpers.register(new SmokestackPlacement());

    private SmokestackPlacement() {
    }

    public static void init() {
    }

    @Override
    public Predicate<ItemStack> getItemPredicate() {
        return stack -> stack.getItem() instanceof BlockItem item && item.getBlock() instanceof SmokestackBlock;
    }

    @Override
    public Predicate<BlockState> getStatePredicate() {
        return state -> state.getBlock() instanceof SmokestackBlock && !state.getValue(SlantSide.SLANT).isSlanted()
                || state.getBlock() instanceof SmokestackSegmentBlock;
    }

    @Override
    public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult ray) {
        StackTrim trim = heldTrim(player);
        if (state.getBlock() instanceof SmokestackSegmentBlock own && !own.isFlat()
                && ray.getDirection().getAxis().isHorizontal()
                && held(player).getItem() instanceof BlockItem item && item.getBlock() == own.stackBlock()) {
            BlockPos side = pos.relative(ray.getDirection());
            if (!level.isInWorldBounds(side) || !level.getBlockState(side).canBeReplaced()) {
                return PlacementOffset.fail();
            }
            return PlacementOffset.success(side, placed -> own.computeState(level, side,
                    own.defaultBlockState().setValue(TrimmedSmokestackBlock.TRIM, trim)));
        }
        Direction dir = ray.getLocation().y - pos.getY() >= 0.5 ? Direction.UP : Direction.DOWN;
        BlockPos target = pos.relative(dir);
        Block segment = state.getBlock() instanceof TrimmedSmokestackBlock type ? SmokestackSegmentBlock.of(type)
                : state.getBlock() instanceof SmokestackSegmentBlock own ? own : null;
        while (level.getBlockState(target).getBlock() instanceof SmokestackBlock
                || level.getBlockState(target).is(segment)) {
            target = target.relative(dir);
        }
        if (!level.isInWorldBounds(target) || !level.getBlockState(target).canBeReplaced()) {
            return PlacementOffset.fail();
        }
        UnaryOperator<BlockState> settled = BoilerAttach.settled(level, target);
        return PlacementOffset.success(target, placed -> settled.apply(
                placed.hasProperty(TrimmedSmokestackBlock.TRIM) ? placed.setValue(TrimmedSmokestackBlock.TRIM, trim) : placed));
    }

    private ItemStack held(Player player) {
        return getItemPredicate().test(player.getMainHandItem()) ? player.getMainHandItem() : player.getOffhandItem();
    }

    private StackTrim heldTrim(Player player) {
        StackTrim trim = held(player).getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                .get(TrimmedSmokestackBlock.TRIM);
        return trim == null ? StackTrim.NONE : trim;
    }
}
