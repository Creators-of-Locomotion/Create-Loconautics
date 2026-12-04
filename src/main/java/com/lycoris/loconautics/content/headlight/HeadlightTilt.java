package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.foundation.math.TiltedShape;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.function.UnaryOperator;

public final class HeadlightTilt {
    private static final double SPIN = 45;

    private static final double HALF_LENGTH = 0.5;

    private static final double HALF_WIDTH = 3.31 / 16;

    private static final double HEIGHT = 0.5;

    private static final VoxelShape[][] CACHE = new VoxelShape[AttachFace.values().length][4];

    private HeadlightTilt() {
    }

    public static VoxelShape of(VoxelShape straight, AttachFace face, int facingIndex) {
        VoxelShape cached = CACHE[face.ordinal()][facingIndex];
        if (cached != null) return cached;
        int pitchSteps = face == AttachFace.WALL ? 1 : face == AttachFace.CEILING ? 2 : 0;
        int yawSteps = (facingIndex + (face == AttachFace.CEILING ? 2 : 0)) % 4;
        UnaryOperator<Vec3> toBlock = point -> turn(spin(point, SPIN), pitchSteps, yawSteps);
        UnaryOperator<Vec3> toTilted = point -> spin(unturn(point, pitchSteps, yawSteps), -SPIN);
        List<AABB> bars = List.of(
                new AABB(0.5 - HALF_LENGTH, 0, 0.5 - HALF_WIDTH, 0.5 + HALF_LENGTH, HEIGHT, 0.5 + HALF_WIDTH),
                new AABB(0.5 - HALF_WIDTH, 0, 0.5 - HALF_LENGTH, 0.5 + HALF_WIDTH, HEIGHT, 0.5 + HALF_LENGTH));
        VoxelShape shape = TiltedShape.of(straight, bars, toBlock, toTilted);
        CACHE[face.ordinal()][facingIndex] = shape;
        return shape;
    }

    private static Vec3 spin(Vec3 point, double degrees) {
        double sin = Math.sin(Math.toRadians(degrees));
        double cos = Math.cos(Math.toRadians(degrees));
        double dx = point.x - 0.5;
        double dz = point.z - 0.5;
        return new Vec3(0.5 + dx * cos - dz * sin, point.y, 0.5 + dx * sin + dz * cos);
    }

    private static Vec3 turn(Vec3 point, int pitchSteps, int yawSteps) {
        Vec3 out = point;
        for (int i = 0; i < pitchSteps; i++) {
            out = new Vec3(out.x, out.z, 1 - out.y);
        }
        for (int i = 0; i < yawSteps; i++) {
            out = new Vec3(1 - out.z, out.y, out.x);
        }
        return out;
    }

    private static Vec3 unturn(Vec3 point, int pitchSteps, int yawSteps) {
        Vec3 out = point;
        for (int i = 0; i < yawSteps; i++) {
            out = new Vec3(out.z, out.y, 1 - out.x);
        }
        for (int i = 0; i < pitchSteps; i++) {
            out = new Vec3(out.x, 1 - out.z, out.y);
        }
        return out;
    }
}
