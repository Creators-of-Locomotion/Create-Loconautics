package com.lycoris.loconautics.content.copycatlight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public enum Octant {
    WEST_DOWN_NORTH, EAST_DOWN_NORTH, WEST_UP_NORTH, EAST_UP_NORTH,
    WEST_DOWN_SOUTH, EAST_DOWN_SOUTH, WEST_UP_SOUTH, EAST_UP_SOUTH;

    public int bit(Axis axis) {
        return switch (axis) {
            case X -> ordinal() & 1;
            case Y -> ordinal() >> 1 & 1;
            case Z -> ordinal() >> 2 & 1;
        };
    }

    public AABB box() {
        double x = bit(Axis.X) * 0.5;
        double y = bit(Axis.Y) * 0.5;
        double z = bit(Axis.Z) * 0.5;
        return new AABB(x, y, z, x + 0.5, y + 0.5, z + 0.5);
    }

    private static final VoxelShape[] UNIONS = new VoxelShape[256];

    public static VoxelShape union(int mask) {
        VoxelShape cached = UNIONS[mask];
        if (cached == null) {
            cached = Shapes.empty();
            for (Octant octant : values()) {
                if ((mask >> octant.ordinal() & 1) != 0) cached = Shapes.or(cached, octant.shape());
            }
            UNIONS[mask] = cached;
        }
        return cached;
    }

    public VoxelShape shape() {
        return Shapes.create(box());
    }

    public static Octant of(int x, int y, int z) {
        return values()[x | y << 1 | z << 2];
    }

    public static Octant at(Vec3 local) {
        return of(local.x >= 0.5 ? 1 : 0, local.y >= 0.5 ? 1 : 0, local.z >= 0.5 ? 1 : 0);
    }

    public static Octant hit(BlockPos pos, Vec3 click, Direction face) {
        Vec3 local = click.subtract(Vec3.atLowerCornerOf(pos)).subtract(Vec3.atLowerCornerOf(face.getNormal()).scale(0.01));
        return at(local);
    }

    public Octant flip(Axis axis) {
        return values()[ordinal() ^ 1 << axis.ordinal()];
    }

    public Octant next(Direction face) {
        int[] bits = {bit(Axis.X), bit(Axis.Y), bit(Axis.Z)};
        int axis = face.getAxis().ordinal();
        bits[axis] += face.getAxisDirection().getStep();
        return bits[axis] < 0 || bits[axis] > 1 ? null : of(bits[0], bits[1], bits[2]);
    }
}
