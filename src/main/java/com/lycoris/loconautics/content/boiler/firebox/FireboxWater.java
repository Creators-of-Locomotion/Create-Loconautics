package com.lycoris.loconautics.content.boiler.firebox;

import com.lycoris.loconautics.content.boiler.BoilerContributions;
import com.lycoris.loconautics.content.boiler.BoilerStructure;
import com.lycoris.loconautics.content.boiler.BoilerTags;
import com.lycoris.loconautics.content.boiler.BoilerWater;
import com.lycoris.loconautics.content.boiler.BoilerWaterSource;
import com.lycoris.loconautics.content.boiler.barrel.BarrelConnectorBlockEntity;
import com.lycoris.loconautics.content.boiler.barrel.BoilerBarrelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

// server only
final class FireboxWater {
    private final FireboxBlockEntity owner;
    private final FluidTank tank = new FluidTank(0, stack -> stack.getFluid() == Fluids.WATER) {
        @Override
        protected void onContentsChanged() {
            owner.setChanged();
        }
    };
    private final TankSource source = new TankSource();
    private final Map<BlockPos, Integer> barrels = new HashMap<>();
    int inflowCooldown;
    int lastDrawn;

    FireboxWater(FireboxBlockEntity owner) {
        this.owner = owner;
    }

    FluidTank tank() {
        return tank;
    }

    @Nullable
    BoilerWaterSource source() {
        return owner.getStructure() == null ? null : source;
    }

    void setCapacity(int millibuckets) {
        source.setWaterCapacity(millibuckets);
    }

    void balance() {
        source.balance();
    }

    void drainInlets() {
        if (inflowCooldown > 0) inflowCooldown--;
        refill();
    }

    void refill() {
        BoilerStructure structure = owner.getStructure();
        if (structure == null) return;
        int room = tank.getSpace();
        if (room <= 0) return;

        Level level = owner.getLevel();
        for (BlockPos connector : structure.connectorPositions()) {
            if (room <= 0) break;
            if (level.getBlockEntity(connector)
                    instanceof BarrelConnectorBlockEntity be) {
                room -= accept(be.drainBuffer(room));
            }
        }

        BoilerWaterSource socket = socket(structure);
        if (socket != null && room > 0) {
            accept(socket.drawWater(room));
        }
    }

    int fillFromHose(FluidStack resource, IFluidHandler.FluidAction action) {
        if (owner.getStructure() == null || resource.getFluid() != Fluids.WATER) return 0;
        int filled = tank.fill(resource, action);
        if (filled > 0 && action.execute()) inflowCooldown = FireboxBlockEntity.DISPLAY_TICKS;
        return filled;
    }

    boolean draw(float steamLeaving) {
        BoilerWaterSource injector = source();
        if (injector == null) {
            lastDrawn = 0;
            return false;
        }

        int wanted = BoilerWater.wanted(owner.getStructure().boilerCapacity(), steamLeaving);
        if (wanted <= 0) {
            lastDrawn = 0;
            return injector.getWaterAmount() > 0;
        }

        int drawn = injector.drawWater(wanted);
        lastDrawn = drawn;
        if (drawn <= 0) {
            return false;
        }

        injector.returnWater(BoilerWater.recycled(drawn));
        return true;
    }

    void park() {
        Level level = owner.getLevel();
        if (level == null) return;
        int totalCapacity = trackedCapacity();
        int water = tank.getFluidAmount();
        for (Map.Entry<BlockPos, Integer> barrel : barrels.entrySet()) {
            if (level.getBlockEntity(barrel.getKey()) instanceof BoilerBarrelBlockEntity be) {
                be.storeWater(BoilerWater.share(water, barrel.getValue(), totalCapacity));
            }
        }
        barrels.clear();
        tank.setFluid(FluidStack.EMPTY);
    }

    void reconcile() {
        Level level = owner.getLevel();
        BoilerStructure structure = owner.getStructure();
        Set<BlockPos> current = structure == null ? Set.of() : new HashSet<>(structure.boilerPositions());
        int totalCapacity = trackedCapacity();
        int water = tank.getFluidAmount();
        int leaving = 0;
        Iterator<Map.Entry<BlockPos, Integer>> it = barrels.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Integer> barrel = it.next();
            BlockPos pos = barrel.getKey();
            if (current.contains(pos) || !level.isLoaded(pos)) continue;
            int share = BoilerWater.share(water, barrel.getValue(), totalCapacity);
            if (!level.getBlockState(pos).is(BoilerTags.BOILER_BODY)) {
                leaving += share;
            } else if (level.getBlockEntity(pos) instanceof BoilerBarrelBlockEntity be) {
                be.storeWater(share);
                leaving += share;
            }
            it.remove();
        }
        if (leaving > 0) tank.drain(leaving, IFluidHandler.FluidAction.EXECUTE);
        for (BlockPos pos : current) {
            barrels.put(pos, BoilerContributions.waterCapacityOf(level.getBlockState(pos)));
        }
        owner.setChanged();
    }

    void reclaim() {
        Level level = owner.getLevel();
        for (BlockPos pos : owner.getStructure().boilerPositions()) {
            int room = tank.getSpace();
            if (room <= 0) return;
            if (level.getBlockEntity(pos) instanceof BoilerBarrelBlockEntity barrel) {
                int taken = barrel.takeWater(room);
                if (taken > 0) tank.fill(new FluidStack(Fluids.WATER, taken), IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    void copyFrom(FireboxWater other) {
        tank.setCapacity(other.tank.getCapacity());
        tank.setFluid(other.tank.getFluid().copy());
        barrels.clear();
        barrels.putAll(other.barrels);
    }

    void reset() {
        tank.setFluid(FluidStack.EMPTY);
        tank.setCapacity(0);
        barrels.clear();
    }

    void forgetBarrels() {
        barrels.clear();
    }

    void shift(BlockPos shift) {
        Map<BlockPos, Integer> moved = new HashMap<>();
        barrels.forEach((pos, capacity) -> moved.put(pos.offset(shift), capacity));
        barrels.clear();
        barrels.putAll(moved);
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("WaterTank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("TankCapacity", tank.getCapacity());
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, Integer> barrel : barrels.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Pos", barrel.getKey().asLong());
            entry.putInt("Capacity", barrel.getValue());
            list.add(entry);
        }
        tag.put("TrackedBarrels", list);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        tank.setCapacity(tag.getInt("TankCapacity"));
        tank.readFromNBT(registries, tag.getCompound("WaterTank"));
        barrels.clear();
        ListTag list = tag.getList("TrackedBarrels", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            barrels.put(BlockPos.of(entry.getLong("Pos")), entry.getInt("Capacity"));
        }
    }

    @Nullable
    private BoilerWaterSource socket(BoilerStructure structure) {
        if (structure.injectorPos() == null) return null;
        return owner.getLevel().getBlockEntity(structure.injectorPos()) instanceof BoilerWaterSource socket
                ? socket : null;
    }

    private int accept(int millibuckets) {
        if (millibuckets <= 0) return 0;
        inflowCooldown = FireboxBlockEntity.DISPLAY_TICKS;
        return tank.fill(new FluidStack(
                        Fluids.WATER, millibuckets),
                IFluidHandler.FluidAction.EXECUTE);
    }

    private int trackedCapacity() {
        int total = 0;
        for (int capacity : barrels.values()) total += capacity;
        return total;
    }

    private final class TankSource implements BoilerWaterSource {
        @Override
        public int getWaterAmount() {
            int amount = tank.getFluidAmount();
            for (IFluidHandler linked : linkedTanks()) amount += waterIn(linked);
            return amount;
        }

        @Override
        public int getWaterCapacity() {
            int capacity = tank.getCapacity();
            for (IFluidHandler linked : linkedTanks()) capacity += waterRoom(linked);
            return capacity;
        }

        @Override
        public int drawWater(int millibuckets) {
            if (millibuckets <= 0) return 0;
            int drawn = tank.drain(millibuckets, IFluidHandler.FluidAction.EXECUTE).getAmount();
            for (IFluidHandler linked : linkedTanks()) {
                if (drawn >= millibuckets) break;
                drawn += linked.drain(new FluidStack(Fluids.WATER, millibuckets - drawn),
                        IFluidHandler.FluidAction.EXECUTE).getAmount();
            }
            return drawn;
        }

        void balance() {
            List<IFluidHandler> tanks = linkedTanks();
            if (tanks.isEmpty()) return;
            long total = getWaterAmount();
            long capacity = getWaterCapacity();
            if (capacity <= 0) return;

            int pool = tank.getFluidAmount();
            int[] targets = new int[tanks.size()];
            for (int i = 0; i < tanks.size(); i++) {
                IFluidHandler linked = tanks.get(i);
                targets[i] = (int) (total * waterRoom(linked) / capacity);
                int excess = waterIn(linked) - targets[i];
                if (excess > 0) {
                    pool += linked.drain(new FluidStack(Fluids.WATER, excess), IFluidHandler.FluidAction.EXECUTE)
                            .getAmount();
                }
            }
            for (int i = 0; i < tanks.size() && pool > 0; i++) {
                IFluidHandler linked = tanks.get(i);
                int missing = Math.min(pool, targets[i] - waterIn(linked));
                if (missing > 0) {
                    pool -= linked.fill(new FluidStack(Fluids.WATER, missing), IFluidHandler.FluidAction.EXECUTE);
                }
            }
            int kept = Math.min(pool, tank.getCapacity());
            tank.setFluid(kept > 0 ? new FluidStack(Fluids.WATER, kept) : FluidStack.EMPTY);
            for (int i = 0; i < tanks.size() && pool > kept; i++) {
                pool -= tanks.get(i).fill(new FluidStack(Fluids.WATER, pool - kept),
                        IFluidHandler.FluidAction.EXECUTE);
            }
        }

        private static int waterIn(IFluidHandler linked) {
            int amount = 0;
            for (int i = 0; i < linked.getTanks(); i++) {
                FluidStack fluid = linked.getFluidInTank(i);
                if (fluid.getFluid() == Fluids.WATER) amount += fluid.getAmount();
            }
            return amount;
        }

        private static int waterRoom(IFluidHandler linked) {
            int room = 0;
            for (int i = 0; i < linked.getTanks(); i++) {
                FluidStack fluid = linked.getFluidInTank(i);
                if (fluid.isEmpty() || fluid.getFluid() == Fluids.WATER) room += linked.getTankCapacity(i);
            }
            return room;
        }

        private List<IFluidHandler> linkedTanks() {
            BoilerStructure structure = owner.getStructure();
            if (structure == null || structure.tankPositions().isEmpty()) return List.of();
            List<IFluidHandler> tanks = new ArrayList<>();
            for (BlockPos pos : structure.tankPositions()) {
                IFluidHandler linked = owner.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
                if (linked != null) tanks.add(linked);
            }
            return tanks;
        }

        @Override
        public void returnWater(int millibuckets) {
            if (millibuckets <= 0) return;
            tank.fill(new FluidStack(
                            Fluids.WATER, millibuckets),
                    IFluidHandler.FluidAction.EXECUTE);
        }

        @Override
        public void setWaterCapacity(int millibuckets) {
            int capacity = Math.max(0, millibuckets);
            if (tank.getCapacity() == capacity) return;
            tank.setCapacity(capacity);
            int overflow = tank.getFluidAmount() - capacity;
            if (overflow > 0) {
                tank.drain(overflow,
                        IFluidHandler.FluidAction.EXECUTE);
            }
            owner.setChanged();
        }
    }
}
