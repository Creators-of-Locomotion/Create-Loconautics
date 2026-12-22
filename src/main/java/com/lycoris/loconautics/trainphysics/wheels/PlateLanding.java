package com.lycoris.loconautics.trainphysics.wheels;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.common.sable.SubLevelData;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.lycoris.loconautics.foundation.LogFormat.shortId;

public final class PlateLanding {
    private static final double LANDING_FALL = 2.0;

    private static final Map<UUID, Double> FALL = new HashMap<>();

    private PlateLanding() {
    }

    public static void register() {
        SableEventPlatform.INSTANCE.onPhysicsTick(PlateLanding::beforeSubstep);
        SableEventPlatform.INSTANCE.onPostPhysicsTick(PlateLanding::afterSubstep);
    }

    private static void beforeSubstep(SubLevelPhysicsSystem system, double timeStep) {
        ServerLevel level = system.getLevel();
        for (SableTrain train : SableTrainRegistry.all()) {
            ServerSubLevel car = derailedCar(level, train);
            RigidBodyHandle handle = car == null ? null : RigidBodyHandle.of(car);
            if (handle != null) {
                FALL.put(car.getUniqueId(), handle.getLinearVelocity(new Vector3d()).y);
            }
        }
    }

    private static void afterSubstep(SubLevelPhysicsSystem system, double timeStep) {
        ServerLevel level = system.getLevel();
        for (SableTrain train : SableTrainRegistry.all()) {
            ServerSubLevel car = derailedCar(level, train);
            Double before = car == null ? null : FALL.remove(car.getUniqueId());
            RigidBodyHandle handle = before == null ? null : RigidBodyHandle.of(car);
            if (handle == null || before > -LANDING_FALL) {
                continue;
            }
            double rebound = handle.getLinearVelocity(new Vector3d()).y;
            if (rebound <= 0.0) {
                continue;
            }
            cancelRise(handle, rebound);
            GhostWheelBodies.forEachPlate(train, (plateLevel, plate) -> {
                RigidBodyHandle plateHandle = RigidBodyHandle.of(plate);
                double rise = plateHandle == null ? 0.0 : plateHandle.getLinearVelocity(new Vector3d()).y;
                if (rise > 0.0) {
                    cancelRise(plateHandle, rise);
                }
            });
            LoconauticsConstants.TRACE.info("[landing] car={} fell={} rebound={} cancelled",
                    shortId(car.getUniqueId()), -before, rebound);
        }
    }

    private static void cancelRise(RigidBodyHandle handle, double rise) {
        handle.addLinearAndAngularVelocity(new Vector3d(0.0, -rise, 0.0), new Vector3d());
    }

    private static ServerSubLevel derailedCar(ServerLevel level, SableTrain train) {
        if (level == null || train.level() != level || train.car() == null || train.isGhost()
                || !train.isDerailed()) {
            return null;
        }
        ServerSubLevel sub = SubLevelData.resolve(level, train.car().subLevelId());
        return sub == null || sub.isRemoved() ? null : sub;
    }
}
