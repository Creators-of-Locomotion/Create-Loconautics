package com.lycoris.loconautics.common.copycat;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public enum CopycatPlacement implements StringRepresentable {

    TOP("top", 0),
    CENTER("center", -2),
    BOTTOM("bottom", -4);

    public static final EnumProperty<CopycatPlacement> PLACEMENT =
            EnumProperty.create("placement", CopycatPlacement.class);

    public static final DirectionProperty SPIN = DirectionProperty.create("spin", Direction.Plane.HORIZONTAL);

    private final String name;
    private final int pixels;

    CopycatPlacement(String name, int pixels) {
        this.name = name;
        this.pixels = pixels;
    }

    public int pixels() {
        return pixels;
    }

    public float blocks() {
        return pixels / 16.0f;
    }

    public static CopycatPlacement aimedAt(BlockPlaceContext context) {
        double height = context.getClickLocation().y - context.getClickedPos().getY();
        if (height > 2.0 / 3.0) {
            return TOP;
        }
        return height > 1.0 / 3.0 ? CENTER : BOTTOM;
    }

    // offset of a neighbor along the plate height, for plates lying flat that follows the spin
    public static int heightOffset(Direction facing, Direction spin, int dx, int dy, int dz) {
        int along = switch (spin) {
            case EAST -> -dx;
            case SOUTH -> -dz;
            case WEST -> dx;
            default -> dz;
        };
        return switch (facing) {
            case UP -> along;
            case DOWN -> -along;
            default -> dy;
        };
    }

    public CopycatPlacement next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
