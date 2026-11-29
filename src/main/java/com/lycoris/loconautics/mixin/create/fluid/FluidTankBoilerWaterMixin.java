package com.lycoris.loconautics.mixin.create.fluid;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.lycoris.loconautics.content.boiler.BoilerTankGuard;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FluidTankBlockEntity.class, remap = false)
public abstract class FluidTankBoilerWaterMixin {
    @Unique
    private final BoilerTankGuard loconautics$boilerGuard = new BoilerTankGuard();

    @ModifyReturnValue(method = "createInventory", at = @At("RETURN"))
    private SmartFluidTank loconautics$waterOnlyAtBoiler(SmartFluidTank tank) {
        FluidTankBlockEntity self = (FluidTankBlockEntity) (Object) this;
        tank.setValidator(stack -> loconautics$boilerGuard.accepts(self.getLevel(), stack, () -> {
            BlockPos pos = self.getBlockPos();
            int width = self.getWidth();
            return BlockPos.betweenClosed(pos, pos.offset(width - 1, self.getHeight() - 1, width - 1));
        }));
        return tank;
    }
}
