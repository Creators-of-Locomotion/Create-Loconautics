package com.lycoris.loconautics.client.boilerbogey;

import com.lycoris.loconautics.client.BoilerBogeyPartials;
import com.lycoris.loconautics.common.track.Gauge;
import com.lycoris.loconautics.content.boiler.bogey.BogeyPiece;
import com.lycoris.loconautics.content.boiler.bogey.BoilerBogeyWheels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.trains.bogey.BogeyVisual;
import com.simibubi.create.foundation.render.SpecialModels;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.InstanceTypes;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

// client only, the instanced draw path of the steam bogey
@OnlyIn(Dist.CLIENT)
public class BoilerBogeyVisual implements BogeyVisual {

    private final Gauge gauge;
    private final VisualizationContext ctx;
    private final List<TransformedInstance> all = new ArrayList<>();
    private final BoilerBogeyGear.Sample sample = new BoilerBogeyGear.Sample();
    private TransformedInstance[] moving = new TransformedInstance[0];
    private int[] drawn = new int[0];
    private TransformedInstance[] fixed = new TransformedInstance[0];
    private int[] fixedDrawn = new int[0];
    private String key = "";
    private int light;

    public BoilerBogeyVisual(Gauge gauge, VisualizationContext ctx, float partialTick,
                             boolean inContraption) {
        this.gauge = gauge;
        this.ctx = ctx;
    }

    private TransformedInstance create(PartialModel model) {
        TransformedInstance instance = ctx.instancerProvider()
                .instancer(InstanceTypes.TRANSFORMED, SpecialModels.smoothLit(model))
                .createInstance();
        instance.setZeroTransform().light(light).setChanged();
        all.add(instance);
        return instance;
    }

    private void rebuild(String next, BoilerBogeyGearVariant gear, CompoundTag bogeyData) {
        for (TransformedInstance instance : all) instance.delete();
        all.clear();
        key = next;
        int[] picked = new int[gear.part.length];
        int count = 0;
        for (int i = 0; i < gear.part.length; i++) {
            BogeyPiece piece = BogeyPiece.of(gear.part[i]);
            if (piece == null || BogeyPiece.paint(gear.part[i], bogeyData) != null) picked[count++] = i;
        }
        drawn = Arrays.copyOf(picked, count);
        moving = new TransformedInstance[count];
        for (int n = 0; n < count; n++) {
            String name = gear.part[drawn[n]];
            moving[n] = create(BoilerBogeyPartials.part(gauge, name, BogeyPiece.paint(name, bogeyData)));
        }
        int[] fixedPicked = new int[gear.staticPart.length];
        int fixedCount = 0;
        for (int i = 0; i < gear.staticPart.length; i++) {
            BogeyPiece piece = BogeyPiece.of(gear.staticPart[i]);
            if (piece == null || BogeyPiece.paint(gear.staticPart[i], bogeyData) != null) fixedPicked[fixedCount++] = i;
        }
        fixedDrawn = Arrays.copyOf(fixedPicked, fixedCount);
        fixed = new TransformedInstance[fixedCount];
        for (int n = 0; n < fixedCount; n++) {
            String name = gear.staticPart[fixedDrawn[n]];
            fixed[n] = create(BoilerBogeyPartials.part(gauge, name, BogeyPiece.paint(name, bogeyData)));
        }
    }

    @Override
    public void update(CompoundTag bogeyData, float wheelAngle, PoseStack poseStack) {
        int pairs = BoilerBogeyWheels.read(bogeyData);
        float turn = BoilerBogeyWheels.pistonsRear(bogeyData) ? 180f : 0f;
        float angle = turn == 0f ? wheelAngle : -wheelAngle;
        BoilerBogeyGearVariant gear = BoilerBogeyGear.variant(pairs, BogeyPiece.CHASSIS.count(bogeyData));
        StringBuilder built = new StringBuilder().append(pairs).append('|').append(BogeyPiece.CHASSIS.count(bogeyData));
        built.append('|').append(BoilerBogeyWheels.color(bogeyData));
        for (BogeyPiece piece : BogeyPiece.values()) built.append('|').append(piece.color(bogeyData));
        String next = built.toString();
        if (!next.equals(key)) rebuild(next, gear, bogeyData);
        BoilerBogeyGear.sample(gear, angle, sample);
        for (int n = 0; n < moving.length; n++) {
            int i = drawn[n];
            TransformedInstance instance = moving[n].setTransform(poseStack).rotateYDegrees(turn);
            for (int k : gear.chain[gear.partBone[i]]) {
                float[] pivot = gear.origin[k];
                instance.translate(sample.x[k] / 16f, sample.y[k] / 16f, sample.z[k] / 16f)
                        .translate(pivot[0] / 16f, pivot[1] / 16f, pivot[2] / 16f).rotateXDegrees(sample.turn[k])
                        .translate(-pivot[0] / 16f, -pivot[1] / 16f, -pivot[2] / 16f);
            }
            float[] center = gear.partCenter[i];
            instance.translate(BoilerBogeyPartials.lateral(gauge, gear.part[i], center[0]) / 16f, center[1] / 16f, center[2] / 16f).translate(-0.5f, -0.5f, -0.5f).setChanged();
        }
        for (int n = 0; n < fixed.length; n++) {
            int i = fixedDrawn[n];
            float[] center = gear.staticCenter[i];
            fixed[n].setTransform(poseStack).rotateYDegrees(turn)
                    .translate(BoilerBogeyPartials.lateral(gauge, gear.staticPart[i], center[0]) / 16f, center[1] / 16f, center[2] / 16f).translate(-0.5f, -0.5f, -0.5f).setChanged();
        }
    }

    @Override
    public void hide() {
        for (TransformedInstance instance : all) instance.setZeroTransform().setChanged();
    }

    @Override
    public void updateLight(int packedLight) {
        light = packedLight;
        for (TransformedInstance instance : all) instance.light(packedLight).setChanged();
    }

    @Override
    public void collectCrumblingInstances(Consumer<@Nullable Instance> consumer) {
        all.forEach(consumer);
    }

    @Override
    public void delete() {
        for (TransformedInstance instance : all) instance.delete();
    }
}
