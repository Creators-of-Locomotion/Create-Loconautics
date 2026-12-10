package com.lycoris.loconautics.content.boiler.bogey;

import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

// a null piece is the wheel
public class BogeyPieceItem extends Item {
    @Nullable
    private final BogeyPiece piece;
    private final String color;

    public BogeyPieceItem(@Nullable BogeyPiece piece, String color) {
        super(new Item.Properties());
        this.piece = piece;
        this.color = color;
    }

    @Nullable
    public BogeyPiece piece() {
        return piece;
    }

    public String color() {
        return color;
    }
}
