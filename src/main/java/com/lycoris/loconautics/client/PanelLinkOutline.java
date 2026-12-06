package com.lycoris.loconautics.client;

import net.minecraft.world.phys.AABB;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.outliner.Outline;
import net.createmod.catnip.render.PonderRenderTypes;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.List;

final class PanelLinkOutline extends Outline {
    private static final int DIM = 0x2f9e44;

    private static final int BRIGHT = 0x7dff8a;

    private static final double DASH = 0.2;

    private static final double PERIOD = 0.4;

    private static final double BLOCKS_PER_TICK = 0.03;

    private static final double SOLID = 1;

    private static final double FARTHEST = 512;

    private static final double HEAD_LENGTH = 0.25;

    private static final double HEAD_SPREAD = 0.15;

    private Vec3 from = Vec3.ZERO;

    private List<AABB> targets = List.of();

    void set(Vec3 start, List<AABB> ends) {
        from = start;
        targets = ends;
    }

    static int pulse() {
        float wave = (float) Math.sin(AnimationTickHolder.getRenderTime() * 0.15f);
        return Color.mixColors(DIM, BRIGHT, 0.5f + 0.5f * wave);
    }

    @Override
    public void render(PoseStack poseStack, SuperRenderTypeBuffer buffer, Vec3 camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        VertexConsumer consumer = buffer.getBuffer(PonderRenderTypes.outlineSolid());
        params.colored(pulse());
        params.loadColor(colorTemp);
        Vec3 start = inWorld(level, from, partialTick);
        for (AABB target : targets) {
            drawLink(poseStack, consumer, camera, start, inWorld(level, target.getCenter(), partialTick), target);
        }
    }

    private static Vec3 inWorld(ClientLevel level, Vec3 pos, float partialTick) {
        if (!(Sable.HELPER.getContaining(level, pos) instanceof ClientSubLevel body)) return pos;
        Vector3d world = body.renderPose(partialTick).transformPosition(new Vector3d(pos.x, pos.y, pos.z));
        return new Vec3(world.x, world.y, world.z);
    }

    private void drawLink(PoseStack poseStack, VertexConsumer consumer, Vec3 camera, Vec3 start, Vec3 center,
                          AABB target) {
        Vec3 span = center.subtract(start);
        double distance = span.length();
        // a body the client has not got yet leaves its end in the plot, millions of blocks of dashes
        if (distance < 0.01 || distance > FARTHEST) return;
        Vec3 way = span.scale(1 / distance);
        // stops at the face of the bound box, a tip at its center would be buried
        double face = Math.min(target.getXsize() / 2 / Math.abs(way.x),
                Math.min(target.getYsize() / 2 / Math.abs(way.y), target.getZsize() / 2 / Math.abs(way.z)));
        double length = distance - face;
        if (length <= 0) return;
        double solidFrom = Math.max(0, length - SOLID);
        double offset = AnimationTickHolder.getRenderTime() * BLOCKS_PER_TICK % PERIOD;
        for (double at = offset - PERIOD; at < solidFrom; at += PERIOD) {
            double dashStart = Math.max(0, at);
            double dashEnd = Math.min(solidFrom, at + DASH);
            if (dashEnd > dashStart) {
                segment(poseStack, consumer, camera, start.add(way.scale(dashStart)), start.add(way.scale(dashEnd)));
            }
        }
        Vec3 tip = start.add(way.scale(length));
        segment(poseStack, consumer, camera, start.add(way.scale(solidFrom)), tip);
        Vec3 back = tip.subtract(way.scale(Math.min(HEAD_LENGTH, length)));
        Vec3 side = way.cross(camera.subtract(tip)).normalize().scale(HEAD_SPREAD);
        segment(poseStack, consumer, camera, back.add(side), tip);
        segment(poseStack, consumer, camera, back.subtract(side), tip);
    }

    private void segment(PoseStack poseStack, VertexConsumer consumer, Vec3 camera, Vec3 start, Vec3 end) {
        bufferCuboidLine(poseStack, consumer, camera, new Vector3d(start.x, start.y, start.z),
                new Vector3d(end.x, end.y, end.z), params.getLineWidth(), colorTemp, 0xF000F0, true);
    }
}
