package com.lycoris.loconautics.content.dashboard;

import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.lycoris.loconautics.content.controls.panelgauge.GaugeBlockEntity;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.redstone.link.controller.LecternControllerBlockEntity;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import com.simibubi.create.content.redstone.link.controller.LinkedControllerClientHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

public class DashboardBlockEntity extends GaugeBlockEntity {
    private static final QuadrantSlot[] SLOTS = {QuadrantSlot.TOP_RIGHT, QuadrantSlot.TOP_LEFT};

    private static final String SHOWN_TAG = "ShownItems";

    private static final int TURNS = 8;

    private static final String USER_TAG = "User";

    private final Map<QuadrantSlot, ShownItem> shown = new EnumMap<>(QuadrantSlot.class);

    private UUID user;
    private UUID previousUser;
    private QuadrantSlot usedSlot;
    private boolean stoppedThisTick;

    public record ShownItem(ItemStack stack, int turn) {}

    public enum Content { EMPTY, ITEM, GAUGE, CONTROLLER }

    public DashboardBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public QuadrantSlot[] slots() {
        return SLOTS;
    }

    @Nullable
    public ShownItem shownItem(QuadrantSlot slot) {
        return shown.get(slot);
    }

    public Collection<ShownItem> shownItems() {
        return shown.values();
    }

    public Content content(QuadrantSlot slot) {
        if (controllerSlot() != null) return Content.CONTROLLER;
        if (hasPart(slot)) return Content.GAUGE;
        return shown.containsKey(slot) ? Content.ITEM : Content.EMPTY;
    }

    @Nullable
    public QuadrantSlot controllerSlot() {
        for (QuadrantSlot slot : SLOTS) {
            if (showsController(slot)) return slot;
        }
        return null;
    }

    public QuadrantSlot occupant(QuadrantSlot slot) {
        QuadrantSlot controller = controllerSlot();
        return controller == null ? slot : controller;
    }

    public boolean showItem(QuadrantSlot slot, ItemStack stack) {
        if (AllItems.LINKED_CONTROLLER.isIn(stack)) {
            for (QuadrantSlot each : SLOTS) {
                if (content(each) != Content.EMPTY) return false;
            }
            slot = SLOTS[0];
        } else if (content(slot) != Content.EMPTY) {
            return false;
        }
        shown.put(slot, new ShownItem(stack.copyWithCount(1), 0));
        notifyUpdate();
        return true;
    }

    public void turnItem(QuadrantSlot slot) {
        ShownItem item = shown.get(slot);
        if (item == null) return;
        shown.put(slot, new ShownItem(item.stack(), (item.turn() + 1) % TURNS));
        notifyUpdate();
    }

    public ItemStack takeItem(QuadrantSlot slot) {
        if (slot == usedSlot) stopUsing(null);
        ShownItem item = shown.remove(slot);
        if (item == null) return ItemStack.EMPTY;
        notifyUpdate();
        return item.stack();
    }

    public boolean showsController(QuadrantSlot slot) {
        ShownItem item = shown.get(slot);
        return item != null && AllItems.LINKED_CONTROLLER.isIn(item.stack());
    }

    public boolean hasUser() {
        return user != null;
    }

    public boolean isUsedBy(Player player) {
        return user != null && user.equals(player.getUUID());
    }

    public ItemStack usedController() {
        ShownItem item = usedSlot == null ? null : shown.get(usedSlot);
        return item == null ? ItemStack.EMPTY : item.stack();
    }

    public void tryStartUsing(Player player, QuadrantSlot slot) {
        if (stoppedThisTick || user != null || !showsController(slot)
                || LecternControllerBlockEntity.playerIsUsingLectern(player)
                || !LecternControllerBlockEntity.playerInRange(player, level, worldPosition)) return;
        user = player.getUUID();
        usedSlot = slot;
        player.getPersistentData().putBoolean("IsUsingLecternController", true);
        notifyUpdate();
    }

    public void stopUsing(@Nullable Player player) {
        if (player == null && user != null && level instanceof ServerLevel server
                && server.getEntity(user) instanceof Player found) {
            player = found;
        }
        user = null;
        usedSlot = null;
        if (player != null) player.getPersistentData().remove("IsUsingLecternController");
        stoppedThisTick = true;
        notifyUpdate();
    }

    @Override
    public void remove() {
        if (level != null && !level.isClientSide && user != null) stopUsing(null);
        super.remove();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) return;
        if (level.isClientSide) {
            CatnipServices.PLATFORM.executeOnClientOnly(() -> this::toggleControllerOnClient);
            previousUser = user;
            return;
        }
        stoppedThisTick = false;
        if (user == null || !(level instanceof ServerLevel server)) return;
        Entity entity = server.getEntity(user);
        if (!(entity instanceof Player player)) {
            stopUsing(null);
        } else if (!showsController(usedSlot) || !LecternControllerBlockEntity.playerIsUsingLectern(player)
                || !LecternControllerBlockEntity.playerInRange(player, level, worldPosition)) {
            stopUsing(player);
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void toggleControllerOnClient() {
        UUID self = Minecraft.getInstance().player.getUUID();
        if (user == null && self.equals(previousUser)) {
            LinkedControllerClientHandler.deactivateInLectern();
        } else if (previousUser == null && self.equals(user)) {
            LinkedControllerClientHandler.activateInLectern(worldPosition);
        }
    }

    @Override
    public boolean isFull() {
        return controllerSlot() != null || partCount() + shown.size() >= SLOTS.length;
    }

    @Nullable
    @Override
    public QuadrantSlot firstFreeSlot(QuadrantSlot preferred) {
        if (isFree(preferred)) return preferred;
        for (QuadrantSlot slot : SLOTS) {
            if (isFree(slot)) return slot;
        }
        return null;
    }

    private boolean isFree(QuadrantSlot slot) {
        return content(slot) == Content.EMPTY;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        CompoundTag items = new CompoundTag();
        shown.forEach((slot, item) -> {
            CompoundTag entry = (CompoundTag) item.stack().save(registries);
            entry.putInt("Turn", item.turn());
            items.put(slot.getSerializedName(), entry);
        });
        tag.put(SHOWN_TAG, items);
        if (clientPacket && user != null) {
            tag.putUUID(USER_TAG, user);
            tag.putString("UsedSlot", usedSlot.getSerializedName());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        shown.clear();
        CompoundTag items = tag.getCompound(SHOWN_TAG);
        for (QuadrantSlot slot : SLOTS) {
            CompoundTag entry = items.getCompound(slot.getSerializedName());
            ItemStack stack = ItemStack.parseOptional(registries, entry);
            if (!stack.isEmpty()) shown.put(slot, new ShownItem(stack, entry.getInt("Turn") % TURNS));
        }
        if (clientPacket) {
            user = tag.hasUUID(USER_TAG) ? tag.getUUID(USER_TAG) : null;
            usedSlot = null;
            for (QuadrantSlot slot : SLOTS) {
                if (slot.getSerializedName().equals(tag.getString("UsedSlot"))) usedSlot = slot;
            }
        }
    }
}
