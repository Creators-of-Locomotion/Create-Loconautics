package com.lycoris.loconautics.mixin.create.fluid;

import com.lycoris.loconautics.content.block.boltedcasing.BoltedCasings;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.AxisPipeBlock;
import com.simibubi.create.content.fluids.pipes.EncasedPipeBlock;
import net.createmod.catnip.data.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AxisPipeBlock.class, remap = false)
public abstract class BoltedGlassPipeEncaseMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void loconautics$encaseBolted(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hitResult,
                                          CallbackInfoReturnable<ItemInteractionResult> cir) {
        String color = BoltedCasings.colorOf(stack);
        if (color == null) {
            return;
        }
        cir.setReturnValue(ItemInteractionResult.SUCCESS);
        if (level.isClientSide) {
            return;
        }
        BlockState encased = BoltedCasings.VARIANTS.get(color).pipe().get().defaultBlockState();
        for (Direction d : Iterate.directionsInAxis(((AxisPipeBlock) (Object) this).getAxis(state))) {
            encased = encased.setValue(EncasedPipeBlock.FACING_TO_PROPERTY_MAP.get(d), true);
        }
        FluidTransportBehaviour.cacheFlows(level, pos);
        level.setBlockAndUpdate(pos, encased);
        FluidTransportBehaviour.loadFlows(level, pos);
    }
}
