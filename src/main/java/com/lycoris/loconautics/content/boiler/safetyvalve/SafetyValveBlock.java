package com.lycoris.loconautics.content.boiler.safetyvalve;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public abstract class SafetyValveBlock extends Block implements IWrenchable, IBE<SafetyValveBlockEntity> {
    public SafetyValveBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<SafetyValveBlockEntity> getBlockEntityClass() {
        return SafetyValveBlockEntity.class;
    }
}
