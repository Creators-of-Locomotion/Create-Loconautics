package com.lycoris.loconautics.content.boiler.bogey;

import com.lycoris.loconautics.client.ClientAccess;
import com.lycoris.loconautics.content.analogcontroller.AnalogControllerMenu;
import com.lycoris.loconautics.content.frequency.BindFrequencyMenu;
import com.lycoris.loconautics.network.PacketTargets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class BoilerBogeyMenu extends BindFrequencyMenu<BoilerBogeyBlockEntity> {

    public static final BogeyPiece[] SLOT_PIECES = {BogeyPiece.CHASSIS, BogeyPiece.FRAME, null, BogeyPiece.PISTONS,
            BogeyPiece.VALVE, BogeyPiece.RODS};
    public static final int[][] SLOT_AT = {{100, 18}, {133, 24}, {139, 57}, {133, 90}, {100, 96}, {67, 90}};
    private static final int FIRST_PIECE_SLOT = 44;

    public boolean toolbox;

    public BoilerBogeyMenu(MenuType<?> type, int id, Inventory inv, RegistryFriendlyByteBuf extraData) {
        super(type, id, inv, extraData,
                Component.translatable(AnalogControllerMenu.FORWARD_KEY),
                Component.translatable(AnalogControllerMenu.BACKWARD_KEY),
                Component.translatable(AnalogControllerMenu.LEFT_KEY),
                Component.translatable(AnalogControllerMenu.RIGHT_KEY));
    }

    public BoilerBogeyMenu(MenuType<?> type, int id, Inventory inv, BoilerBogeyBlockEntity be) {
        super(type, id, inv, be,
                Component.translatable(AnalogControllerMenu.FORWARD_KEY),
                Component.translatable(AnalogControllerMenu.BACKWARD_KEY),
                Component.translatable(AnalogControllerMenu.LEFT_KEY),
                Component.translatable(AnalogControllerMenu.RIGHT_KEY));
    }

    public BoilerBogeyBlockEntity bogey() {
        return contentHolder;
    }

    @Override
    protected int rowCount() {
        return 4;
    }

    @Override
    protected void addSlots() {
        super.addSlots();
        BogeyPieceHandler pieces = new BogeyPieceHandler(contentHolder);
        for (int i = 0; i < SLOT_PIECES.length; i++) {
            addSlot(new PieceSlot(pieces, i, SLOT_AT[i][0], SLOT_AT[i][1]));
        }
    }

    // else a broken bogey gives its pieces twice
    @Override
    public boolean stillValid(Player player) {
        if (contentHolder == null || contentHolder.isRemoved()) return false;
        return !(player instanceof ServerPlayer server)
                || PacketTargets.usable(server, contentHolder.getBlockPos(), BoilerBogeyBlockEntity.class) == contentHolder;
    }

    public static boolean isPieceSlot(Slot slot) {
        return slot instanceof PieceSlot;
    }

    // create treats these as ghost slots
    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId < FIRST_PIECE_SLOT) {
            super.clicked(slotId, button, type, player);
            return;
        }
        if (!player.mayBuild()) return;
        if (type == ClickType.QUICK_MOVE) {
            quickMoveStack(player, slotId);
            return;
        }
        if (type != ClickType.PICKUP) return;
        Slot slot = getSlot(slotId);
        ItemStack carried = getCarried();
        ItemStack held = slot.getItem();
        boolean left = button == 0;
        if (carried.isEmpty()) {
            int amount = left ? held.getCount() : (held.getCount() + 1) / 2;
            setCarried(slot.safeTake(amount, amount, player));
        } else if (held.isEmpty() || ItemStack.isSameItemSameComponents(held, carried)) {
            setCarried(slot.safeInsert(carried, left ? carried.getCount() : 1));
        } else if (carried.getCount() == 1 && slot.mayPickup(player) && slot.mayPlace(carried)) {
            slot.setByPlayer(carried);
            setCarried(held);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < FIRST_PIECE_SLOT) return super.quickMoveStack(player, index);
        if (!player.mayBuild()) return ItemStack.EMPTY;
        Slot slot = getSlot(index);
        int count = slot.getItem().getCount();
        ItemStack taken = slot.safeTake(count, count, player);
        if (!taken.isEmpty()) player.getInventory().placeItemBackInInventory(taken);
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !isPieceSlot(slot) && super.canDragTo(slot);
    }

    @Override
    protected BoilerBogeyBlockEntity createOnClient(RegistryFriendlyByteBuf extraData) {
        BlockEntity be = ClientAccess.level().getBlockEntity(extraData.readBlockPos());
        if (be instanceof BoilerBogeyBlockEntity bogey) {
            bogey.loadWithComponents(extraData.readNbt(), extraData.registryAccess());
            toolbox = extraData.readBoolean();
            return bogey;
        }
        return null;
    }

    @Override
    protected ItemStackHandler createGhostInventory() {
        ItemStackHandler handler = new ItemStackHandler(8);
        if (contentHolder != null) {
            handler.setStackInSlot(0, contentHolder.throttleLinks().getFirstFreqA().copy());
            handler.setStackInSlot(1, contentHolder.throttleLinks().getFirstFreqB().copy());
            handler.setStackInSlot(2, contentHolder.throttleLinks().getSecondFreqA().copy());
            handler.setStackInSlot(3, contentHolder.throttleLinks().getSecondFreqB().copy());
            handler.setStackInSlot(4, contentHolder.steerLinks().getFirstFreqA().copy());
            handler.setStackInSlot(5, contentHolder.steerLinks().getFirstFreqB().copy());
            handler.setStackInSlot(6, contentHolder.steerLinks().getSecondFreqA().copy());
            handler.setStackInSlot(7, contentHolder.steerLinks().getSecondFreqB().copy());
        }
        return handler;
    }

    @Override
    protected void saveData(BoilerBogeyBlockEntity be) {
        if (be == null) return;
        be.setSpeedFrequency(ghostInventory.getStackInSlot(0), ghostInventory.getStackInSlot(1));
        be.setDirectionFrequency(ghostInventory.getStackInSlot(2), ghostInventory.getStackInSlot(3));
        be.setLeftFrequency(ghostInventory.getStackInSlot(4), ghostInventory.getStackInSlot(5));
        be.setRightFrequency(ghostInventory.getStackInSlot(6), ghostInventory.getStackInSlot(7));
    }

    private class PieceSlot extends SlotItemHandler {
        PieceSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean isActive() {
            return toolbox;
        }

        // the default empties the slot
        @Override
        public int getMaxStackSize(ItemStack stack) {
            return getMaxStackSize();
        }
    }
}
