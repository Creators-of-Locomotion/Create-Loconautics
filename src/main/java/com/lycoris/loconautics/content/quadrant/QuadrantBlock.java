package com.lycoris.loconautics.content.quadrant;

import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class QuadrantBlock extends FaceAttachedHorizontalDirectionalBlock implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public static final double CENTER_OFFSET = 4;

    private static final VoxelShape[] FULL = new VoxelShape[Direction.values().length];

    static {
        FULL[Direction.DOWN.ordinal()] = Block.box(0, 0, 0, 16, 2, 16);
        FULL[Direction.UP.ordinal()] = Block.box(0, 14, 0, 16, 16, 16);
        FULL[Direction.NORTH.ordinal()] = Block.box(0, 0, 0, 16, 16, 2);
        FULL[Direction.SOUTH.ordinal()] = Block.box(0, 0, 14, 16, 16, 16);
        FULL[Direction.WEST.ordinal()] = Block.box(0, 0, 0, 2, 16, 16);
        FULL[Direction.EAST.ordinal()] = Block.box(14, 0, 0, 16, 16, 16);
    }

    protected QuadrantBlock(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState().setValue(WATERLOGGED, false);
        for (BooleanProperty slot : QuadrantSlot.PROPERTIES) {
            state = state.setValue(slot, false);
        }
        registerDefaultState(state);
    }

    public static VoxelShape[][][] buildShapes(double[] slotBox) {
        return buildShapes(slotBox, false);
    }

    public static VoxelShape[][][] buildShapes(double[] slotBox, boolean centered) {
        return buildShapes(slotBox, centered, CENTER_OFFSET);
    }

    public static VoxelShape[][][] buildShapes(double[] slotBox, boolean centered, double centerZ) {
        return buildShapes(slotBox, centered, centered, centerZ);
    }

    public static VoxelShape[][][] buildShapes(double[] slotBox, boolean centerX, boolean centerRow, double centerZ) {
        VoxelShape[][][] shapes =
                new VoxelShape[AttachFace.values().length][4][QuadrantSlot.values().length];

        int[] faceRot = {0, 0, 0};
        faceRot[AttachFace.FLOOR.ordinal()] = 0;
        faceRot[AttachFace.WALL.ordinal()] = 90;
        faceRot[AttachFace.CEILING.ordinal()] = 180;

        for (AttachFace face : AttachFace.values()) {
            for (int facingIndex = 0; facingIndex < 4; facingIndex++) {
                int ceiling = face == AttachFace.CEILING ? 2 : 0;
                int yaw = (facingIndex + ceiling) % 4 * 90;
                for (QuadrantSlot slot : QuadrantSlot.values()) {
                    double offX = centerX ? CENTER_OFFSET : slot.modelX;
                    double offZ = centerRow ? centerZ : slot.modelZ;
                    double[] box = {
                            slotBox[0] + offX, slotBox[1], slotBox[2] + offZ,
                            slotBox[3] + offX, slotBox[4], slotBox[5] + offZ,
                    };
                    box = rotateX(box, faceRot[face.ordinal()]);
                    box = rotateY(box, yaw);
                    shapes[face.ordinal()][facingIndex][slot.ordinal()] =
                            Block.box(box[0], box[1], box[2], box[3], box[4], box[5]);
                }
            }
        }
        return shapes;
    }

    protected static int yawIndex(Direction facing) {
        return (facing.get2DDataValue() + 2) % 4;
    }

    protected static VoxelShape fullShape(BlockState state) {
        return FULL[getConnectedDirection(state).getOpposite().ordinal()];
    }

    private static double[] rotateX(double[] b, int degrees) {
        double[] out = b;
        for (int i = 0; i < degrees / 90; i++) {
            out = normalize(new double[]{out[0], out[2], 16 - out[1], out[3], out[5], 16 - out[4]});
        }
        return out;
    }

    private static double[] rotateY(double[] b, int degrees) {
        double[] out = b;
        for (int i = 0; i < degrees / 90; i++) {
            out = normalize(new double[]{16 - out[2], out[1], out[0], 16 - out[5], out[4], out[3]});
        }
        return out;
    }

    private static double[] normalize(double[] b) {
        return new double[]{
                Math.min(b[0], b[3]), Math.min(b[1], b[4]), Math.min(b[2], b[5]),
                Math.max(b[0], b[3]), Math.max(b[1], b[4]), Math.max(b[2], b[5]),
        };
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACE, FACING));
        builder.add(WATERLOGGED);
        builder.add(QuadrantSlot.PROPERTIES);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction direction = getConnectedDirection(state).getOpposite();
        BlockPos target = pos.relative(direction);
        return level.getBlockState(target).isFaceSturdy(level, target, direction.getOpposite());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState placement = super.getStateForPlacement(context);
        if (placement == null) return null;
        placement = placement.setValue(WATERLOGGED,
                context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
        if (placement.getValue(FACE) == AttachFace.FLOOR) {
            placement = placement.setValue(FACING, placement.getValue(FACING).getOpposite());
        }
        return placement;
    }

    public QuadrantSlot targetedSlot(BlockPos pos, BlockState state, Vec3 clickLocation) {
        return getTargetedSlot(pos, state, clickLocation);
    }

    public static boolean mountedOn(BlockState state, Direction face) {
        return getConnectedDirection(state) == face;
    }

    public static int[] getTargetedCell(BlockPos pos, BlockState state, Vec3 clickLocation) {
        double bestDistance = Double.MAX_VALUE;
        int[] best = {0, 0};
        Vec3 localClick = clickLocation.subtract(Vec3.atLowerCornerOf(pos));
        float xRot = Mth.RAD_TO_DEG * getXRot(state);
        float yRot = Mth.RAD_TO_DEG * getYRot(state);
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 3; y++) {
                Vec3 vec = new Vec3(.25 + x * .25, 0, .25 + y * .25);
                vec = VecHelper.rotateCentered(vec, 180, Axis.Y);
                vec = VecHelper.rotateCentered(vec, xRot + 90, Axis.X);
                vec = VecHelper.rotateCentered(vec, yRot, Axis.Y);
                double diff = vec.distanceToSqr(localClick);
                if (diff > bestDistance) continue;
                bestDistance = diff;
                best = new int[] {x, y};
            }
        }
        return best;
    }

    public static boolean aimedAtCenter(BlockPos pos, BlockState state, Vec3 clickLocation) {
        Vec3 localClick = clickLocation.subtract(Vec3.atLowerCornerOf(pos));
        Vec3 vec = VecHelper.rotateCentered(new Vec3(.5, 0, .5), 180, Axis.Y);
        vec = VecHelper.rotateCentered(vec, Mth.RAD_TO_DEG * getXRot(state) + 90, Axis.X);
        vec = VecHelper.rotateCentered(vec, Mth.RAD_TO_DEG * getYRot(state), Axis.Y);
        return vec.distanceToSqr(localClick) < 0.0324;
    }

    public static QuadrantSlot getTargetedSlot(BlockPos pos, BlockState state, Vec3 clickLocation) {
        double bestDistance = Double.MAX_VALUE;
        QuadrantSlot bestSlot = QuadrantSlot.BOTTOM_LEFT;
        Vec3 localClick = clickLocation.subtract(Vec3.atLowerCornerOf(pos));
        float xRot = Mth.RAD_TO_DEG * getXRot(state);
        float yRot = Mth.RAD_TO_DEG * getYRot(state);

        for (QuadrantSlot slot : QuadrantSlot.values()) {
            Vec3 vec = new Vec3(.25 + slot.xOffset * .5, 0, .25 + slot.yOffset * .5);
            vec = VecHelper.rotateCentered(vec, 180, Axis.Y);
            vec = VecHelper.rotateCentered(vec, xRot + 90, Axis.X);
            vec = VecHelper.rotateCentered(vec, yRot, Axis.Y);

            double diff = vec.distanceToSqr(localClick);
            if (diff > bestDistance) continue;
            bestDistance = diff;
            bestSlot = slot;
        }
        return bestSlot;
    }

    public static float getXRot(BlockState state) {
        AttachFace face = state.getOptionalValue(FACE).orElse(AttachFace.FLOOR);
        return face == AttachFace.CEILING ? Mth.PI / 2 : face == AttachFace.FLOOR ? -Mth.PI / 2 : 0;
    }

    public static float getYRot(BlockState state) {
        Direction facing = state.getOptionalValue(FACING).orElse(Direction.SOUTH);
        AttachFace face = state.getOptionalValue(FACE).orElse(AttachFace.FLOOR);
        return (face == AttachFace.CEILING ? Mth.PI : 0)
                + AngleHelper.rad(AngleHelper.horizontalAngle(facing));
    }
}
