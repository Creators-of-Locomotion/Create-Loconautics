package com.lycoris.loconautics.content.boiler.firebox;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

// both sides
final class FireboxDisplay {
    boolean valid;
    float su;
    float rpm;
    float efficiency;
    boolean overfired;
    int water;
    int wasteGas;
    int remainingSeconds;
    float temperatureJitter;
    float waterJitter;
    float pressure;
    float maxSu;
    float bogeyDemand;
    float fire;
    boolean noStack;
    int waterCapacity;
    int sizeLevels;
    int fireLevels;
    int boilerLevel;
    int maxLevel = 12;
    boolean bogeys;
    @Nullable String step;
    @Nullable String optionalStep;
    String bogeyStep = "";

    void save(CompoundTag tag) {
        tag.putBoolean("DispValid", valid);
        tag.putFloat("DispSu", su);
        tag.putFloat("DispRpm", rpm);
        tag.putFloat("DispEfficiency", efficiency);
        tag.putBoolean("DispOverfired", overfired);
        tag.putInt("DispWater", water);
        tag.putInt("DispWasteGas", wasteGas);
        tag.putInt("DispRemaining", remainingSeconds);
        tag.putFloat("DispTempJitter", temperatureJitter);
        tag.putFloat("DispPressure", pressure);
        tag.putFloat("DispMaxSu", maxSu);
        tag.putFloat("DispBogeyDemand", bogeyDemand);
        tag.putFloat("DispFire", fire);
        tag.putBoolean("DispNoStack", noStack);
        tag.putInt("DispWaterCapacity", waterCapacity);
        tag.putInt("DispSizeLevels", sizeLevels);
        tag.putInt("DispFireLevels", fireLevels);
        tag.putInt("DispLevel", boilerLevel);
        tag.putInt("DispMaxLevel", maxLevel);
        tag.putBoolean("DispBogeys", bogeys);
        tag.putString("DispStep", step == null ? "" : step);
        tag.putString("DispOptionalStep", optionalStep == null ? "" : optionalStep);
        tag.putString("DispBogeyStep", bogeyStep);
    }

    void load(CompoundTag tag) {
        valid = tag.getBoolean("DispValid");
        su = tag.getFloat("DispSu");
        rpm = tag.getFloat("DispRpm");
        efficiency = tag.getFloat("DispEfficiency");
        overfired = tag.getBoolean("DispOverfired");
        water = tag.getInt("DispWater");
        wasteGas = tag.getInt("DispWasteGas");
        remainingSeconds = tag.getInt("DispRemaining");
        temperatureJitter = tag.getFloat("DispTempJitter");
        pressure = tag.getFloat("DispPressure");
        maxSu = tag.getFloat("DispMaxSu");
        bogeyDemand = tag.getFloat("DispBogeyDemand");
        fire = tag.getFloat("DispFire");
        noStack = tag.getBoolean("DispNoStack");
        waterCapacity = tag.getInt("DispWaterCapacity");
        sizeLevels = tag.getInt("DispSizeLevels");
        fireLevels = tag.getInt("DispFireLevels");
        boilerLevel = tag.getInt("DispLevel");
        maxLevel = tag.contains("DispMaxLevel") ? tag.getInt("DispMaxLevel") : 12;
        bogeys = tag.getBoolean("DispBogeys");
        step = tag.getString("DispStep");
        optionalStep = tag.getString("DispOptionalStep");
        bogeyStep = tag.getString("DispBogeyStep");
    }
}
