package com.lycoris.loconautics.content.quadrant;

import com.lycoris.loconautics.common.RedstoneLinkPair;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Arrays;

public final class SlotLinks {
    private final SlotBlockEntity<?, ?> owner;
    private final RedstoneLinkPair[] pairs;
    private final int[] power;

    SlotLinks(SlotBlockEntity<?, ?> owner, int size) {
        this.owner = owner;
        this.pairs = new RedstoneLinkPair[size];
        this.power = new int[size];
    }

    public int power(int slot) {
        return power[slot];
    }

    public ItemStack first(int slot) {
        return pairs[slot] == null ? ItemStack.EMPTY : pairs[slot].getFirstFreqA();
    }

    public ItemStack second(int slot) {
        return pairs[slot] == null ? ItemStack.EMPTY : pairs[slot].getFirstFreqB();
    }

    public void set(int slot, ItemStack first, ItemStack second) {
        if (first.isEmpty() && second.isEmpty()) {
            clear(slot);
            return;
        }
        RedstoneLinkPair pair = pairs[slot];
        if (pair == null) {
            pair = new RedstoneLinkPair(owner, strength -> receive(slot, strength), strength -> {});
            pairs[slot] = pair;
        }
        pair.setFirstFrequency(first, second);
        power[slot] = 0;
        Level level = owner.getLevel();
        if (level != null && !level.isClientSide) pair.register(level);
    }

    public void clear(int slot) {
        power[slot] = 0;
        RedstoneLinkPair pair = pairs[slot];
        if (pair == null) return;
        pairs[slot] = null;
        if (owner.getLevel() != null) pair.unregister(owner.getLevel());
    }

    public void move(int from, int to) {
        ItemStack first = first(from).copy();
        ItemStack second = second(from).copy();
        clear(from);
        set(to, first, second);
    }

    public void registerAll(Level level) {
        if (level.isClientSide) return;
        for (RedstoneLinkPair pair : pairs) {
            if (pair != null) pair.register(level);
        }
    }

    public void unregisterAll(Level level) {
        for (RedstoneLinkPair pair : pairs) {
            if (pair != null) pair.unregister(level);
        }
    }

    private void receive(int slot, int strength) {
        if (power[slot] == strength) return;
        power[slot] = strength;
        owner.setChanged();
        owner.notifyUpdate();
    }

    public void write(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int slot = 0; slot < pairs.length; slot++) {
            if (pairs[slot] == null) continue;
            CompoundTag entry = new CompoundTag();
            entry.putByte("Slot", (byte) slot);
            entry.put("A", first(slot).saveOptional(registries));
            entry.put("B", second(slot).saveOptional(registries));
            entry.putByte("Power", (byte) power[slot]);
            list.add(entry);
        }
        tag.put("Links", list);
    }

    public void read(CompoundTag tag, HolderLookup.Provider registries) {
        Level level = owner.getLevel();
        if (level != null) unregisterAll(level);
        Arrays.fill(pairs, null);
        Arrays.fill(power, 0);
        for (Tag raw : tag.getList("Links", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) raw;
            int slot = entry.getByte("Slot");
            if (slot < 0 || slot >= pairs.length) continue;
            RedstoneLinkPair pair = new RedstoneLinkPair(owner, strength -> receive(slot, strength), strength -> {});
            pair.setFirstFrequency(ItemStack.parseOptional(registries, entry.getCompound("A")),
                    ItemStack.parseOptional(registries, entry.getCompound("B")));
            pairs[slot] = pair;
            power[slot] = Math.max(0, Math.min(15, entry.getByte("Power")));
        }
    }
}
