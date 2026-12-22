package com.lycoris.loconautics.client;

import com.lycoris.loconautics.client.light.BeamParams;
import com.lycoris.loconautics.client.light.BeamRenderer;
import com.lycoris.loconautics.client.light.BeamSource;
import com.lycoris.loconautics.common.light.LightSettings;
import com.lycoris.loconautics.content.copycatlight.CopycatLightBlockEntity;
import com.lycoris.loconautics.content.copycatlight.LightCube;
import com.lycoris.loconautics.content.copycatlight.Octant;
import com.lycoris.loconautics.content.headlight.HeadlightBlockEntity;
import com.lycoris.loconautics.content.headlight.HeadlightLensColors;
import com.lycoris.loconautics.content.headlight.HeadlightPart;
import com.lycoris.loconautics.content.headlight.HeadlightType;
import com.lycoris.loconautics.content.quadrant.QuadrantFrame;
import com.lycoris.loconautics.content.quadrant.QuadrantSlot;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;

public final class HeadlightBeams implements BeamSource {
    public static final HeadlightBeams INSTANCE = new HeadlightBeams();

    private static final float MAX_POWER = 15.0f;

    private static final float[][] SMALL_LENSES = {{4, 5, 4}};

    private static final float[][] MEDIUM_LENSES = {{4, 7, 4}};

    private static final float[][] BIG_LENSES = {{4, 8, 4}};

    private static final float[][] DOUBLE_LENSES = {{4, 5, 4}, {4, 5, 11}};

    private record BeamKey(HeadlightBlockEntity light, QuadrantSlot slot, int lens) {
    }

    private record CubeKey(CopycatLightBlockEntity light, Octant octant) {
    }

    private HeadlightBeams() {
    }

    @Override
    public void submit(float partialTick, Vec3 camera) {
        if (HeadlightVanillaLight.enabled()) return;
        Level level = Minecraft.getInstance().level;
        if (level == null) return;
        for (HeadlightBlockEntity light : HeadlightBlockEntity.TRACKER.in(level)) {
            ClientSubLevel sub = Sable.HELPER.getContainingClient(light);
            Pose3dc pose = sub == null ? null : sub.renderPose(partialTick);
            for (QuadrantSlot slot : light.slots()) {
                HeadlightPart part = light.getPart(slot);
                if (part == null || !part.light().on()) continue;
                int power = light.power(slot);
                if (power <= 0) continue;
                submitPart(light, slot, part, power, pose);
            }
        }
        for (CopycatLightBlockEntity light : CopycatLightBlockEntity.TRACKER.in(level)) {
            if (light.litMask() != 0) submitCubes(light, partialTick);
        }
    }

    private static void submitCubes(CopycatLightBlockEntity light, float partialTick) {
        ClientSubLevel sub = Sable.HELPER.getContainingClient(light);
        Pose3dc pose = sub == null ? null : sub.renderPose(partialTick);
        BlockPos pos = light.getBlockPos();
        for (Octant octant : light.slots()) {
            LightCube cube = light.getPart(octant);
            if (cube == null || cube.plain() || !cube.light().on() || light.power(octant) <= 0) continue;
            Octant ahead = octant.next(cube.facing());
            if (ahead != null && light.hasPart(ahead)) continue;
            LightSettings settings = cube.light();
            Vec3 normal = Vec3.atLowerCornerOf(cube.facing().getNormal());
            Vec3 lens = octant.box().getCenter().add(normal.scale(0.25)).add(Vec3.atLowerCornerOf(pos));
            Vector3d world = new Vector3d(lens.x, lens.y, lens.z);
            Vector3d dir = new Vector3d(normal.x, normal.y, normal.z);
            if (pose != null) {
                pose.transformPosition(world);
                pose.transformNormal(dir);
            }
            dir.normalize();
            int power = light.power(octant);
            int rgb = settings.isAuto() ? HeadlightLensColors.beam(cube.lens()) : settings.rgb();
            float range = Math.max(LightSettings.MIN_RANGE, settings.range() * power / MAX_POWER);
            float intensity = Math.min(LightSettings.MAX_INTENSITY,
                    LightSettings.MAX_INTENSITY * power / MAX_POWER * settings.intensity());
            BeamRenderer.submit(new CubeKey(light, octant), new BeamParams(
                    world.x, world.y, world.z, (float) dir.x, (float) dir.y, (float) dir.z,
                    range, settings.angleRad(), settings.nearRadius(), rgb,
                    intensity, settings.density(), settings.falloff()));
        }
    }

    private static void submitPart(HeadlightBlockEntity light, QuadrantSlot slot, HeadlightPart part, int power,
                                   Pose3dc pose) {
        LightSettings settings = part.light();
        BlockState state = light.getBlockState();
        BlockPos pos = light.getBlockPos();
        PoseStack ms = new PoseStack();
        QuadrantFrame.place(ms, state);
        ms.translate(light.offsetX(slot) / 16f, 0, light.offsetZ(slot) / 16f);
        Matrix4f frame = ms.last().pose();
        Vector3f local = frame.transformDirection(0, 1, 0, new Vector3f()).normalize();
        Vector3d dir = new Vector3d(local.x, local.y, local.z);
        if (pose != null) {
            pose.transformNormal(dir);
        }
        dir.normalize();
        int rgb = settings.isAuto() ? HeadlightLensColors.beam(part.lens()) : settings.rgb();
        float range = Math.max(LightSettings.MIN_RANGE, settings.range() * power / MAX_POWER);
        float intensity = Math.min(LightSettings.MAX_INTENSITY,
                LightSettings.MAX_INTENSITY * power / MAX_POWER * settings.intensity());
        float[][] lenses = lenses(light.type());
        Vector3f point = new Vector3f();
        Vector3d world = new Vector3d();
        for (int i = 0; i < lenses.length; i++) {
            frame.transformPosition(lenses[i][0] / 16f, lenses[i][1] / 16f, lenses[i][2] / 16f, point);
            world.set((double) pos.getX() + point.x, (double) pos.getY() + point.y, (double) pos.getZ() + point.z);
            if (pose != null) {
                pose.transformPosition(world);
            }
            BeamRenderer.submit(new BeamKey(light, slot, i), new BeamParams(
                    world.x, world.y, world.z,
                    (float) dir.x, (float) dir.y, (float) dir.z,
                    range, settings.angleRad(), settings.nearRadius(), rgb,
                    intensity, settings.density(), settings.falloff()));
        }
    }

    private static float[][] lenses(HeadlightType type) {
        return switch (type) {
            case SMALL -> SMALL_LENSES;
            case MEDIUM -> MEDIUM_LENSES;
            case BIG -> BIG_LENSES;
            case DOUBLE -> DOUBLE_LENSES;
        };
    }
}
