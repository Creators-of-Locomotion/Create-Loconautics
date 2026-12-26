package com.lycoris.loconautics.content.boiler.firebox;

import com.lycoris.loconautics.content.boiler.BoilerBurn;
import com.lycoris.loconautics.content.boiler.FuelGrade;
import com.lycoris.loconautics.content.boiler.FuelGrades;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.List;

// server only
final class FireboxFuel {
    private final FireboxBlockEntity owner;
    private final ItemStackHandler inventory = new ItemStackHandler(FireboxBlockEntity.FUEL_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return FireboxBlockEntity.isFuel(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            owner.setChanged();
            Level level = owner.getLevel();
            if (level != null && !level.isClientSide) owner.refreshGroup();
        }
    };
    float burnTimeRemaining;
    FuelGrade burningGrade = FuelGrade.NORMAL;
    boolean ignited;

    FireboxFuel(FireboxBlockEntity owner) {
        this.owner = owner;
    }

    ItemStackHandler inventory() {
        return inventory;
    }

    boolean hasFuel() {
        return burnTimeRemaining > 0f || firstSlot() >= 0;
    }

    // with no fire the next fuel in the slot decides
    FuelGrade fireGrade() {
        if (burnTimeRemaining > 0f || first().isEmpty()) return burningGrade;
        return FuelGrades.of(first());
    }

    float queued() {
        float queued = 0f;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack fuel = inventory.getStackInSlot(slot);
            if (FireboxBlockEntity.isFuel(fuel)) queued += (float) fuel.getBurnTime(RecipeType.SMELTING) * fuel.getCount();
        }
        return queued;
    }

    boolean burn(float amount) {
        boolean burned = false;
        while (amount > 0f) {
            if (burnTimeRemaining > 0f) {
                float used = Math.min(amount, burnTimeRemaining);
                burnTimeRemaining -= used;
                amount -= used;
                burned = true;
                continue;
            }
            int slot = firstSlot();
            if (slot < 0) {
                ignited = false;
                break;
            }
            burnTimeRemaining = take(slot);
        }
        if (!hasFuel()) ignited = false;
        return burned;
    }

    boolean insert(Player player, ItemStack held) {
        if (!FireboxBlockEntity.isFuel(held)) return false;
        ItemStack leftover = ItemHandlerHelper.insertItem(inventory, held.copy(), false);
        if (leftover.getCount() == held.getCount()) return false;
        if (!player.isCreative()) held.setCount(leftover.getCount());
        return true;
    }

    void resize(int slots) {
        if (inventory.getSlots() == slots) return;
        List<ItemStack> kept = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            kept.add(inventory.getStackInSlot(slot));
        }
        inventory.setSize(slots);
        for (int slot = 0; slot < kept.size(); slot++) {
            ItemStack stack = kept.get(slot);
            if (stack.isEmpty()) continue;
            if (slot < slots) {
                inventory.setStackInSlot(slot, stack);
            } else {
                spill(stack);
            }
        }
        owner.setChanged();
    }

    ItemStack first() {
        int slot = firstSlot();
        return slot < 0 ? ItemStack.EMPTY : inventory.getStackInSlot(slot);
    }

    int capacity() {
        ItemStack fuel = first();
        int perSlot = Math.min(inventory.getSlotLimit(0),
                fuel.isEmpty() ? Item.DEFAULT_MAX_STACK_SIZE : fuel.getMaxStackSize());
        return inventory.getSlots() * perSlot;
    }

    int held() {
        int held = 0;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            held += inventory.getStackInSlot(slot).getCount();
        }
        return held;
    }

    void drop() {
        if (owner.getLevel() == null) return;
        List<ItemStack> merged = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack held = inventory.getStackInSlot(slot).copy();
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
            if (held.isEmpty()) continue;
            ItemStack same = merged.stream()
                    .filter(stack -> ItemStack.isSameItemSameComponents(stack, held))
                    .findFirst().orElse(null);
            if (same == null) {
                merged.add(held);
            } else {
                same.grow(held.getCount());
            }
        }
        for (ItemStack stack : merged) {
            while (!stack.isEmpty()) {
                spill(stack.split(stack.getMaxStackSize()));
            }
        }
    }

    void dropOne() {
        int slot = firstSlot();
        if (owner.getLevel() == null || slot < 0) return;
        spill(inventory.extractItem(slot, 1, false));
    }

    void copyFrom(FireboxFuel other) {
        inventory.setSize(other.inventory.getSlots());
        for (int slot = 0; slot < other.inventory.getSlots(); slot++) {
            inventory.setStackInSlot(slot, other.inventory.getStackInSlot(slot).copy());
        }
        burnTimeRemaining = other.burnTimeRemaining;
        burningGrade = other.burningGrade;
        ignited = other.ignited;
    }

    void reset() {
        inventory.setSize(FireboxBlockEntity.FUEL_SLOTS);
        inventory.setStackInSlot(0, ItemStack.EMPTY);
        burnTimeRemaining = 0f;
        burningGrade = FuelGrade.NORMAL;
        ignited = false;
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.putFloat("BurnTimeRemaining", burnTimeRemaining);
        tag.putString("BurningGrade", burningGrade.name());
        tag.putBoolean("Ignited", ignited);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        burnTimeRemaining = tag.getFloat("BurnTimeRemaining");
        try {
            burningGrade = FuelGrade.valueOf(tag.getString("BurningGrade"));
        } catch (IllegalArgumentException e) {
            burningGrade = FuelGrade.NORMAL;
        }
        ignited = tag.contains("Ignited") ? tag.getBoolean("Ignited") : burnTimeRemaining > 0f;
    }

    private int take(int slot) {
        ItemStack stack = inventory.getStackInSlot(slot);
        int burnTime = stack.getBurnTime(RecipeType.SMELTING);
        burningGrade = FuelGrades.of(stack);
        ItemStack remainder = stack.getCraftingRemainingItem();
        inventory.extractItem(slot, 1, false);
        spill(remainder);
        return BoilerBurn.fuelTicks(burnTime);
    }

    private int firstSlot() {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (FireboxBlockEntity.isFuel(inventory.getStackInSlot(slot))) return slot;
        }
        return -1;
    }

    private void spill(ItemStack stack) {
        Level level = owner.getLevel();
        if (level == null || stack.isEmpty()) return;
        BlockPos pos = owner.getBlockPos();
        Containers.dropItemStack(level, pos.getX(), pos.getY() + 1, pos.getZ(), stack);
    }
}
