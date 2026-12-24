package com.lycoris.loconautics.content.boiler.firebox;

import com.lycoris.loconautics.config.LoconauticsConfig;
import com.lycoris.loconautics.content.boiler.BoilerState;
import com.lycoris.loconautics.foundation.smoke.SmokeOptions;
import com.lycoris.loconautics.foundation.smoke.SmokeStyle;
import com.lycoris.loconautics.trainphysics.fx.ParticleWorldLock;
import com.lycoris.loconautics.trainphysics.portal.PortalCutsClient;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

// client only
final class FireboxEffects {
    private static final float DOOR_SWING_SPEED = 1.35f;
    private static final float BLOCKED_SMOKE_MIN_DENSITY = 0.5f;
    private static final float BLOCKED_SMOKE_SCALE = 0.35f;
    private static final int BLOCKED_SMOKE_COLOR = 0x2A2622;

    private boolean doorsSwingingOpen;
    private float doorOpenTime;
    private float lastDoorOpenTime;

    float doorOpenTime(float partialTicks) {
        return Mth.lerp(partialTicks, lastDoorOpenTime, doorOpenTime);
    }

    void tickParticles(Level level, BlockPos pos, BlockState state, BoilerState boilerState, float fire) {
        tickCrackle(level, pos, state, boilerState, fire);
        spawnFlames(level, pos, state, boilerState, fire);
    }

    void tickDoors(Level level, BlockPos pos, BlockState state, boolean open, boolean noStack, int wasteGas) {
        lastDoorOpenTime = doorOpenTime;
        if (open != doorsSwingingOpen) {
            level.playLocalSound(pos,
                    open ? SoundEvents.IRON_TRAPDOOR_OPEN
                            : SoundEvents.IRON_TRAPDOOR_CLOSE,
                    SoundSource.BLOCKS, 0.7f, 1.1f, false);
        }
        doorsSwingingOpen = open;
        spewSmoke(level, pos, state, noStack, wasteGas);
        float dir = open ? 1f : -1f;
        doorOpenTime = Math.max(0f,
                Math.min(FireboxBlockEntity.DOOR_SWING_TICKS, doorOpenTime + dir * DOOR_SWING_SPEED));
    }

    // animateTick never runs for blocks on a train
    private void tickCrackle(Level level, BlockPos pos, BlockState state, BoilerState boilerState, float fire) {
        if (!state.getValue(BlockStateProperties.LIT) || fire <= 0f) return;
        int rarity;
        float loudness;
        float lowPitch;
        float highPitch;
        switch (boilerState) {
            case COLD -> { rarity = 40; loudness = 0.3f; lowPitch = 0.5f; highPitch = 0.8f; }
            case WARMING -> { rarity = 30; loudness = 0.6f; lowPitch = 0.6f; highPitch = 1.1f; }
            case HOT -> { rarity = 18; loudness = 0.9f; lowPitch = 0.8f; highPitch = 1.3f; }
            default -> { rarity = 48; loudness = 0.3f; lowPitch = 0.5f; highPitch = 0.7f; }
        }
        RandomSource random = level.random;
        if (random.nextInt(rarity) != 0) return;
        Vec3 at = Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(pos));
        level.playLocalSound(at.x, at.y, at.z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS,
                (loudness + random.nextFloat() * 0.5f) * (0.4f + 0.6f * fire),
                lowPitch + random.nextFloat() * (highPitch - lowPitch), false);
    }

    // plot space on purpose, sable glues these to the body
    private void spawnFlames(Level level, BlockPos pos, BlockState state, BoilerState boilerState, float fire) {
        if (!state.getValue(BlockStateProperties.LIT) || fire <= 0f) return;
        boolean open = doorOpenTime > FireboxBlockEntity.DOOR_SWING_TICKS * 0.3f;
        float base;
        switch (boilerState) {
            case COLD -> base = 0.6f;
            case WARMING -> base = 1.4f;
            case HOT -> base = 2.6f;
            default -> base = 0.4f;
        }
        RandomSource random = level.random;
        // behind a shut door nobody sees them, so only a few
        float expected = base * (0.3f + 0.7f * fire) * (open ? 1f : 0.2f);
        int count = (int) expected + (random.nextFloat() < expected - (int) expected ? 1 : 0);
        Direction face = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction side = face.getClockWise();
        Vec3 center = Vec3.atCenterOf(pos);
        if (PortalCutsClient.hiddenAtPlot(center.x, center.y, center.z)) return;
        for (BlockPos member : FireboxGroups.members(level, pos)) {
            Vec3 cell = Vec3.atCenterOf(member);
            for (int i = 0; i < count; i++) {
                double along = (random.nextDouble() - 0.5) * 0.7;
                double across = (random.nextDouble() - 0.5) * 0.55;
                double up = -0.32 + random.nextDouble() * 0.25;
                ParticleOptions type = random.nextFloat() < 0.6f ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME;
                level.addParticle(type,
                        cell.x + face.getStepX() * along + side.getStepX() * across, cell.y + up,
                        cell.z + face.getStepZ() * along + side.getStepZ() * across,
                        (random.nextDouble() - 0.5) * 0.01, 0.02 + random.nextDouble() * 0.03,
                        (random.nextDouble() - 0.5) * 0.01);
            }
        }
        if (!open) return;
        if (random.nextInt(4) == 0) {
            // thrown out of the door in a loose fan so they do not pile up at the sill
            double lateral = (random.nextDouble() - 0.5) * 0.3;
            double out = 0.05 + random.nextDouble() * 0.12;
            double spread = (random.nextDouble() - 0.5) * 0.08;
            level.addParticle(ParticleTypes.LAVA,
                    center.x + face.getStepX() * 0.42 + side.getStepX() * lateral, center.y - 0.25 + random.nextDouble() * 0.2,
                    center.z + face.getStepZ() * 0.42 + side.getStepZ() * lateral,
                    face.getStepX() * out + side.getStepX() * spread, 0.04 + random.nextDouble() * 0.1,
                    face.getStepZ() * out + side.getStepZ() * spread);
        }
        if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.SMOKE, center.x + (random.nextDouble() - 0.5) * 0.4, center.y + 0.2,
                    center.z + (random.nextDouble() - 0.5) * 0.4, 0.0, 0.015, 0.0);
        }
    }

    // shut doors leak a little, open doors let the fumes out, and the first burst is what piled up inside
    private void spewSmoke(Level level, BlockPos pos, BlockState state, boolean noStack, int wasteGas) {
        if (!state.getValue(BlockStateProperties.LIT) || !noStack) return;
        boolean open = doorOpenTime > FireboxBlockEntity.DOOR_SWING_TICKS * 0.3f;
        if (!open && wasteGas <= 0) return;
        float choke = Math.min(1f, wasteGas / (float) LoconauticsConfig.DRAFT_CHOKE_TICKS.get());
        float density = open ? 1f : BLOCKED_SMOKE_MIN_DENSITY + (1f - BLOCKED_SMOKE_MIN_DENSITY) * choke;
        int count = open ? 2 + Math.round(choke * 6f) : 2;
        float scale = BLOCKED_SMOKE_SCALE * (open ? 1f + choke * 1.5f : 1f);
        double push = open ? 0.04 + 0.08 * choke : 0.03;
        double rise = open ? 0.01 + 0.03 * choke : 0.0;
        Direction face = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Vec3 mouth = Vec3.atCenterOf(pos).add(face.getStepX() * 0.6, -0.1, face.getStepZ() * 0.6);
        if (PortalCutsClient.hiddenAtPlot(mouth.x, mouth.y, mouth.z)) {
            return;
        }
        Vec3 world = Sable.HELPER.projectOutOfSubLevel(level, mouth);
        Vec3 outward = Sable.HELPER.projectOutOfSubLevel(level, mouth.add(face.getStepX(), 0.0, face.getStepZ()))
                .subtract(world);
        for (int i = 0; i < count; i++) {
            if (level.random.nextFloat() > density) continue;
            ParticleWorldLock.addParticle(level, new SmokeOptions(BLOCKED_SMOKE_COLOR, SmokeStyle.LEAK, scale),
                    world.x + (level.random.nextDouble() - 0.5) * 0.3,
                    world.y + level.random.nextDouble() * 0.3,
                    world.z + (level.random.nextDouble() - 0.5) * 0.3,
                    outward.x * push, rise, outward.z * push);
        }
    }
}
