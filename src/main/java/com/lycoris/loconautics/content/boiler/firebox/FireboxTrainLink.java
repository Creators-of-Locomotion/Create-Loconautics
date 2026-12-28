package com.lycoris.loconautics.content.boiler.firebox;

import com.lycoris.loconautics.content.boiler.BoilerStructure;
import com.lycoris.loconautics.content.boiler.steamtakeoff.SteamTakeoffBlockEntity;
import com.lycoris.loconautics.trainphysics.drive.DriveSources;
import com.lycoris.loconautics.trainphysics.drive.TrainDriveSource;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

// server only
final class FireboxTrainLink {
    private final FireboxBlockEntity owner;
    float stressRatio;
    double trainMass = FireboxBlockEntity.NO_TRAIN;
    float subSpeed;
    boolean inSubLevel;

    FireboxTrainLink(FireboxBlockEntity owner) {
        this.owner = owner;
    }

    void readSubLevelSpeed() {
        SubLevel sub = Sable.HELPER.getContaining(owner);
        inSubLevel = sub != null;
        if (sub == null) {
            subSpeed = 0f;
            return;
        }
        BlockPos pos = owner.getBlockPos();
        Vector3d center = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        Vector3d now = sub.logicalPose().transformPosition(center, new Vector3d());
        Vector3d before = sub.lastPose().transformPosition(center, new Vector3d());
        subSpeed = (float) (now.sub(before).length() * 20.0);
    }

    void readAxle() {
        stressRatio = readNetworkStress();
        trainMass = readTrainMass();
    }

    void save(CompoundTag tag) {
        tag.putFloat("DispStress", stressRatio);
        tag.putDouble("DispMass", trainMass);
        tag.putFloat("DispSubSpeed", subSpeed);
        tag.putBoolean("DispInSubLevel", inSubLevel);
    }

    void load(CompoundTag tag) {
        stressRatio = tag.getFloat("DispStress");
        trainMass = tag.contains("DispMass") ? tag.getDouble("DispMass") : FireboxBlockEntity.NO_TRAIN;
        subSpeed = tag.getFloat("DispSubSpeed");
        inSubLevel = tag.getBoolean("DispInSubLevel");
    }

    private float readNetworkStress() {
        BoilerStructure structure = owner.getStructure();
        if (structure == null || structure.takeoffPos() == null) return 0f;
        return owner.getLevel().getBlockEntity(structure.takeoffPos()) instanceof SteamTakeoffBlockEntity takeoff
                ? takeoff.networkStressRatio() : 0f;
    }

    private double readTrainMass() {
        if (!(owner.getLevel() instanceof ServerLevel)) return FireboxBlockEntity.NO_TRAIN;
        SubLevel sub = Sable.HELPER.getContaining(owner);
        if (!(sub instanceof ServerSubLevel serverSub)) return FireboxBlockEntity.NO_TRAIN;
        TrainDriveSource source = DriveSources.resolve(serverSub);
        return source == null ? FireboxBlockEntity.NO_TRAIN : source.trainMass();
    }
}
