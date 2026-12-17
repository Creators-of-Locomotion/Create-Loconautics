package com.lycoris.loconautics.content.block.grate;

import com.lycoris.loconautics.client.LoconauticsPartialModels;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class GrateItemModel extends BakedModelWrapper<BakedModel> {
    private final ItemOverrides overrides = new ItemOverrides() {
        @Override
        public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                  @Nullable LivingEntity entity, int seed) {
            String value = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY)
                    .properties().get(GrateBlock.WRAP.getName());
            GrateWrap wrap = value == null ? GrateWrap.NONE : GrateBlock.WRAP.getValue(value).orElse(GrateWrap.NONE);
            if (wrap == GrateWrap.NONE) return originalModel;
            return new Wrapped(originalModel, LoconauticsPartialModels.GRATE_WRAPS.get(wrap).get());
        }
    };

    public GrateItemModel(BakedModel original) {
        super(original);
    }

    @Override
    public @NotNull ItemOverrides getOverrides() {
        return overrides;
    }

    private static final class Wrapped extends BakedModelWrapper<BakedModel> {
        private final BakedModel overlay;

        private Wrapped(BakedModel original, BakedModel overlay) {
            super(original);
            this.overlay = overlay;
        }

        @Override
        public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                                                 @NotNull RandomSource rand, @NotNull ModelData data,
                                                 @Nullable RenderType renderType) {
            List<BakedQuad> quads = new ArrayList<>(super.getQuads(state, side, rand, data, renderType));
            quads.addAll(overlay.getQuads(state, side, rand, data, renderType));
            return quads;
        }
    }
}
