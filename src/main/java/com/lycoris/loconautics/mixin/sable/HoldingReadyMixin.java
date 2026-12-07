package com.lycoris.loconautics.mixin.sable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.common.sable.SableHolding;
import com.lycoris.loconautics.trainphysics.state.SableTrainPersistence;
import com.lycoris.loconautics.trainphysics.state.TrainResidency;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import dev.ryanhcode.sable.sublevel.storage.holding.SubLevelHoldingChunk;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Iterator;
import java.util.List;
import java.util.UUID;

@Mixin(value = SubLevelHoldingChunk.class, remap = false)
public abstract class HoldingReadyMixin {
    @Shadow
    @Final
    private Object2ObjectMap<UUID, HoldingSubLevel> loadedHoldingSubLevels;

    @Unique
    private boolean loconautics$trainRecord;

    @Unique
    private boolean loconautics$waitLogged;

    // ghost bodies wait for their train
    @WrapOperation(method = "collectReadySubLevels",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/storage/holding/SubLevelHoldingChunk;canLoadSubLevel(Lnet/minecraft/server/level/ServerLevel;Ldev/ryanhcode/sable/sublevel/storage/serialization/SubLevelData;)Z"))
    private boolean loconautics$ghostOwned(ServerLevel level, SubLevelData data, Operation<Boolean> original) {
        return original.call(level, data) && !TrainResidency.ghostOwned(data.uuid());
    }

    @Inject(method = "collectReadySubLevels", at = @At("HEAD"))
    private void loconautics$gatherPartners(CallbackInfo ci, @Local(argsOnly = true) ServerLevel level) {
        SableHolding.gatherPartners(level, (SubLevelHoldingChunk) (Object) this, loadedHoldingSubLevels);
    }

    // live partners are not missing
    @WrapOperation(method = "collectReadySubLevels",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/storage/serialization/SubLevelData;dependencies()Ljava/util/List;"))
    private List<UUID> loconautics$storedPartners(SubLevelData data, Operation<List<UUID>> original,
                                                  @Local(argsOnly = true) ServerLevel level) {
        List<UUID> partners = original.call(data);
        loconautics$trainRecord = SableTrainPersistence.ownsBody(data.uuid());
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (!loconautics$trainRecord || partners == null || container == null) {
            return partners;
        }
        return partners.stream().filter(partner -> container.getSubLevel(partner) == null).toList();
    }

    // sable would drop the car for good
    @WrapOperation(method = "collectReadySubLevels",
            at = @At(value = "INVOKE", target = "Ljava/util/Iterator;remove()V", ordinal = 0))
    private void loconautics$keepWaiting(Iterator<?> records, Operation<Void> original) {
        if (!loconautics$trainRecord) {
            original.call(records);
        }
    }

    @WrapOperation(method = "collectReadySubLevels",
            at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;error(Ljava/lang/String;)V"))
    private void loconautics$quietWait(Logger logger, String message, Operation<Void> original) {
        if (!loconautics$trainRecord) {
            original.call(logger, message);
        } else if (!loconautics$waitLogged) {
            loconautics$waitLogged = true;
            LoconauticsConstants.LOGGER.warn("[residency] a train car in holding chunk {} is waiting for a coupled body that is not stored nearby",
                    ((SubLevelHoldingChunk) (Object) this).getChunkPos());
        }
    }
}
