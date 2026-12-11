package com.lycoris.loconautics.content.boiler.bogey;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// both sides
public class BogeyPieceHandler implements IItemHandlerModifiable {
    @Nullable
    private final BoilerBogeyBlockEntity bogey;

    public BogeyPieceHandler(@Nullable BoilerBogeyBlockEntity bogey) {
        this.bogey = bogey;
    }

    @Override
    public int getSlots() {
        return BoilerBogeyMenu.SLOT_PIECES.length;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (bogey == null) return ItemStack.EMPTY;
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[slot];
        if (piece == null) {
            int pairs = bogey.wheelPairs();
            return pairs == 0 ? ItemStack.EMPTY : bogey.wheelStack(pairs);
        }
        String color = piece.color(bogey.getBogeyData());
        return color == null ? ItemStack.EMPTY
                : new ItemStack(BogeyPieces.item(piece, color), piece.count(bogey.getBogeyData()));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (!isItemValid(slot, stack)) return stack;
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[slot];
        ItemStack there = getStackInSlot(slot);
        if (!there.isEmpty() && !there.is(stack.getItem())) return stack;
        int held = there.getCount();
        int moved = Math.min(stack.getCount(), getSlotLimit(slot) - held);
        if (moved <= 0) return stack;
        if (!simulate) {
            String color = ((BogeyPieceItem) stack.getItem()).color();
            if (piece == null) bogey.setWheels(held + moved, color);
            else bogey.setPiece(piece, color, held + moved);
        }
        return stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStack held = getStackInSlot(slot);
        if (held.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[slot];
        List<String> holds = piece == null
                ? BogeyPiece.wheelsHold(bogey.getBogeyData()) : piece.holds(bogey.getBogeyData());
        int moved = Math.min(amount, held.getCount() - (holds.isEmpty() ? 0 : 1));
        if (moved <= 0) return ItemStack.EMPTY;
        if (!simulate) setStackInSlot(slot, held.copyWithCount(held.getCount() - moved));
        return held.copyWithCount(moved);
    }

    @Override
    public int getSlotLimit(int slot) {
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[slot];
        return piece == null ? BoilerBogeyWheels.MAX_PAIRS : piece.limit();
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (bogey == null) return false;
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[slot];
        if (!(stack.getItem() instanceof BogeyPieceItem item) || item.piece() != piece) return false;
        return piece == null ? bogey.hasChassis() : piece.canInstall(bogey.getBogeyData());
    }

    // menu sync, so no rules here
    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        if (bogey == null) return;
        BogeyPiece piece = BoilerBogeyMenu.SLOT_PIECES[slot];
        if (piece == null) {
            String color = stack.getItem() instanceof BogeyPieceItem wheel
                    ? wheel.color() : BoilerBogeyWheels.color(bogey.getBogeyData());
            bogey.setWheels(stack.getCount(), color);
        } else if (stack.getItem() instanceof BogeyPieceItem item) {
            bogey.setPiece(piece, item.color(), stack.getCount());
        } else {
            bogey.setPiece(piece, null, 0);
        }
    }
}
