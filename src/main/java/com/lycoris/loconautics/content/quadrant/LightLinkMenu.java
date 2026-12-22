package com.lycoris.loconautics.content.quadrant;

import com.lycoris.loconautics.client.ClientAccess;
import com.lycoris.loconautics.content.frequency.BindFrequencyMenu;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.items.ItemStackHandler;

public class LightLinkMenu extends BindFrequencyMenu<LightLinkTarget> {
    public static final String KEY = "gui.loconautics.bind_frequency.light";

    public LightLinkMenu(MenuType<?> type, int id, Inventory inv, RegistryFriendlyByteBuf extraData) {
        super(type, id, inv, extraData, Component.translatable(KEY));
    }

    public LightLinkMenu(MenuType<?> type, int id, Inventory inv, LightLinkTarget target) {
        super(type, id, inv, target, Component.translatable(KEY));
    }

    public static void open(Player player, SlotBlockEntity<?, ?> be, int slot) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        LightLinkTarget target = new LightLinkTarget(be, slot);
        if (!target.canPlayerUse(player)) return;
        serverPlayer.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new LightLinkMenu(LoconauticsRegistries.LIGHT_LINK_MENU.get(), id, inv, target),
                Component.translatable(KEY)), buf -> {
            buf.writeBlockPos(be.getBlockPos());
            buf.writeVarInt(slot);
        });
    }

    @Override
    public boolean stillValid(Player player) {
        return contentHolder != null && contentHolder.canPlayerUse(player);
    }

    @Override
    protected int rowCount() {
        return 1;
    }

    @Override
    protected void addSlots() {
        addPlayerSlots(27, 89);
        addGhostPair(0, 94, 112, 32);
    }

    @Override
    protected LightLinkTarget createOnClient(RegistryFriendlyByteBuf extraData) {
        var pos = extraData.readBlockPos();
        int slot = extraData.readVarInt();
        if (ClientAccess.level().getBlockEntity(pos) instanceof SlotBlockEntity<?, ?> be && slot >= 0
                && slot < be.slots().length) {
            return new LightLinkTarget(be, slot);
        }
        return null;
    }

    @Override
    protected ItemStackHandler createGhostInventory() {
        ItemStackHandler handler = new ItemStackHandler(2);
        if (contentHolder != null) {
            handler.setStackInSlot(0, contentHolder.be().links().first(contentHolder.slot()).copy());
            handler.setStackInSlot(1, contentHolder.be().links().second(contentHolder.slot()).copy());
        }
        return handler;
    }

    @Override
    protected void saveData(LightLinkTarget target) {
        if (target == null || player.level().isClientSide || !target.canPlayerUse(player)) return;
        target.be().setLink(target.slot(), ghostInventory.getStackInSlot(0), ghostInventory.getStackInSlot(1));
    }
}
