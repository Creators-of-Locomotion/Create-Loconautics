package com.lycoris.loconautics.content.smokestack;

import com.lycoris.loconautics.content.boiler.BoilerAttach;
import com.lycoris.loconautics.content.boiler.BoilerShapes;
import com.lycoris.loconautics.content.boiler.slant.SlantSide;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockRotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public class SmokestackSegmentBlock extends Block implements IWrenchable {
    private final Supplier<TrimmedSmokestackBlock> stack;
    private final int width;
    private final int depth;
    private final boolean flat;
    private static final Map<Integer, VoxelShape> SHAPES = new ConcurrentHashMap<>();
    private static final Map<TrimmedSmokestackBlock, SmokestackSegmentBlock> BY_STACK = new ConcurrentHashMap<>();

    public SmokestackSegmentBlock(Properties properties, Supplier<TrimmedSmokestackBlock> stack, int width, int depth,
                                  boolean flat) {
        super(properties);
        this.stack = stack;
        this.width = width;
        this.depth = depth;
        this.flat = flat;
        BlockState state = stateDefinition.any().setValue(TrimmedSmokestackBlock.TRIM, StackTrim.NONE)
                .setValue(SmokestackBlock.RAISED, false).setValue(BoilerAttach.LIFTED, false);
        for (Direction dir : Direction.values()) {
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), dir.getAxis().isVertical());
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PipeBlock.PROPERTY_BY_DIRECTION.values().toArray(new BooleanProperty[0]));
        builder.add(TrimmedSmokestackBlock.TRIM, SmokestackBlock.RAISED, BoilerAttach.LIFTED);
    }

    public static SmokestackSegmentBlock of(TrimmedSmokestackBlock block) {
        return BY_STACK.computeIfAbsent(block, SmokestackSegmentBlock::find);
    }

    private static SmokestackSegmentBlock find(TrimmedSmokestackBlock block) {
        for (DeferredHolder<Block, SmokestackSegmentBlock> holder : SmokestackTypes.SEGMENTS.values()) {
            if (holder.get().stack.get() == block) {
                return holder.get();
            }
        }
        throw new IllegalStateException("No smokestack segment for " + block);
    }

    public TrimmedSmokestackBlock stackBlock() {
        return stack.get();
    }

    boolean joinsDown(BlockState above) {
        return above.is(this) && above.getValue(PipeBlock.DOWN);
    }

    boolean isFlat() {
        return flat;
    }

    boolean connects(LevelReader level, BlockPos pos, Direction dir) {
        BlockState neighbor = level.getBlockState(pos.relative(dir));
        boolean vertical = dir.getAxis().isVertical();
        if (neighbor.is(this)) {
            return vertical || !flat;
        }
        return vertical && neighbor.is(stack.get()) && !neighbor.getValue(SlantSide.SLANT).isSlanted();
    }

    BlockState computeState(LevelReader level, BlockPos pos, BlockState state) {
        BlockState next = state;
        int open = 0;
        Direction last = Direction.UP;
        for (Direction dir : Direction.values()) {
            boolean joined = connects(level, pos, dir);
            next = next.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), joined);
            if (joined) {
                open++;
                last = dir;
            }
        }
        if (flat || open == 0) {
            next = next.setValue(PipeBlock.UP, true).setValue(PipeBlock.DOWN, true);
        } else if (open == 1) {
            next = next.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(last.getOpposite()), true);
        }
        return SmokestackBlock.pose(next, level, pos);
    }

    private BlockState settle(LevelReader level, BlockPos pos, BlockState state) {
        boolean joined = connects(level, pos, Direction.UP);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            joined |= connects(level, pos, dir);
        }
        if (joined) {
            return computeState(level, pos, state);
        }
        BlockState back = stack.get().defaultBlockState().setValue(TrimmedSmokestackBlock.TRIM,
                state.getValue(TrimmedSmokestackBlock.TRIM));
        return SmokestackBlock.fitted(back, level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return settle(level, pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (level.isClientSide) {
            return;
        }
        BlockState next = settle(level, pos, state);
        if (next != state) {
            level.setBlock(pos, next, Block.UPDATE_ALL);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = connections(state);
        int key = ((width * 17 + depth) << 8) | mask << 2
                | (state.getValue(BoilerAttach.LIFTED) ? 2 : 0) | (state.getValue(SmokestackBlock.RAISED) ? 1 : 0);
        return SHAPES.computeIfAbsent(key, k -> buildShape(state));
    }

    public static int connections(BlockState state) {
        int mask = 0;
        for (Direction dir : Direction.values()) {
            if (state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir))) {
                mask |= 1 << dir.ordinal();
            }
        }
        return mask;
    }

    private VoxelShape buildShape(BlockState state) {
        double lo = (16 - width) / 2.0;
        double hi = 16 - lo;
        double front = (16 - depth) / 2.0;
        double back = 16 - front;
        VoxelShape shape = Block.box(lo, lo, front, hi, hi, back);
        for (Direction dir : Direction.values()) {
            if (!state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir))) {
                continue;
            }
            shape = Shapes.or(shape, switch (dir) {
                case UP -> Block.box(lo, hi, front, hi, 16, back);
                case DOWN -> Block.box(lo, 0, front, hi, lo, back);
                case NORTH -> Block.box(lo, lo, 0, hi, hi, front);
                case SOUTH -> Block.box(lo, lo, back, hi, hi, 16);
                case WEST -> Block.box(0, lo, front, lo, hi, back);
                case EAST -> Block.box(hi, lo, front, 16, hi, back);
            });
        }
        return BoilerShapes.raisedIf(BoilerShapes.raisedIf(shape, state.getValue(BoilerAttach.LIFTED)),
                state.getValue(SmokestackBlock.RAISED));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return FluidPipeBlockRotation.rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return FluidPipeBlockRotation.mirror(state, mirror);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return TrimmedSmokestackBlock.withTrim(new ItemStack(stack.get()), state.getValue(TrimmedSmokestackBlock.TRIM));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        StackTrim trim = StackTrim.of(held);
        if (trim == null || !player.mayBuild()) {
            return SmokestackBlock.extend(held, state, level, pos, player, hand, hit);
        }
        return TrimmedSmokestackBlock.applyTrim(held, trim, level, pos, player);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                   BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        SmokestackBlock.refreshColumn(level, pos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (state.getValue(TrimmedSmokestackBlock.TRIM) == StackTrim.NONE) {
            return IWrenchable.super.onWrenched(state, context);
        }
        return TrimmedSmokestackBlock.stripTrim(context);
    }
}
