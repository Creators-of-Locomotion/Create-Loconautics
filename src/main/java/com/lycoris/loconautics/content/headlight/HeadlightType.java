package com.lycoris.loconautics.content.headlight;

import com.lycoris.loconautics.content.quadrant.QuadrantBlock;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

public enum HeadlightType implements StringRepresentable {
    SMALL(false, false, false, new double[]{0, 0, 0, 8, 10, 8}),
    MEDIUM(true, false, false, new double[]{-1, 0, -1, 9, 12, 9}),
    BIG(true, false, true,
            new double[]{-4, 0, 0.69, 12, 8, 7.31},
            new double[]{0.69, 0, -4, 7.31, 8, 12},
            new double[]{-1.66, 0, -1.66, 9.66, 8, 9.66}),
    DOUBLE(false, true, false, new double[]{0, 0, 0, 8, 5, 15});

    private final boolean solo;

    private final boolean column;

    private final boolean centerOnly;

    private final double[][] boxes;

    private final VoxelShape[][][][] shapes = new VoxelShape[HeadlightAlign.values().length][][][];

    HeadlightType(boolean solo, boolean column, boolean centerOnly, double[]... boxes) {
        this.solo = solo;
        this.column = column;
        this.centerOnly = centerOnly;
        this.boxes = boxes;
    }

    public boolean centerOnly() {
        return centerOnly;
    }

    public double centerZ() {
        return column ? 0 : QuadrantBlock.CENTER_OFFSET;
    }

    public boolean solo() {
        return solo;
    }

    public boolean column() {
        return column;
    }

    public QuadrantSlot anchor(QuadrantSlot slot) {
        if (!column) return slot;
        return slot.xOffset == 1 ? QuadrantSlot.BOTTOM_LEFT : QuadrantSlot.BOTTOM_RIGHT;
    }

    public VoxelShape[][][] shapes(HeadlightAlign align) {
        VoxelShape[][][] cached = shapes[align.ordinal()];
        if (cached == null) {
            cached = build(align);
            shapes[align.ordinal()] = cached;
        }
        return cached;
    }

    private VoxelShape[][][] build(HeadlightAlign align) {
        VoxelShape[][][] merged = null;
        for (double[] box : boxes) {
            VoxelShape[][][] part = QuadrantBlock.buildShapes(box, align.centersX, align.centersZ, centerZ());
            if (merged == null) {
                merged = part;
                continue;
            }
            for (int face = 0; face < merged.length; face++) {
                for (int facing = 0; facing < merged[face].length; facing++) {
                    for (int slot = 0; slot < merged[face][facing].length; slot++) {
                        merged[face][facing][slot] =
                                Shapes.or(merged[face][facing][slot], part[face][facing][slot]);
                    }
                }
            }
        }
        return merged;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
