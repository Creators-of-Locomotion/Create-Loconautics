package com.lycoris.loconautics.content.block.grate;

import com.lycoris.loconautics.LoconauticsConstants;
import com.simibubi.create.CreateClient;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import net.createmod.catnip.registry.RegisteredObjectsHelper;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public final class GrateClient {
    private GrateClient() {}

    public static void register() {
        Map<GrateWrap, CTSpriteShiftEntry> wraps = new EnumMap<>(GrateWrap.class);
        for (GrateWrap wrap : GrateWrap.values()) {
            if (wrap == GrateWrap.NONE) continue;
            wraps.put(wrap, CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL,
                    texture("wrap", wrap.getSerializedName()), texture("wrap", wrap.getSerializedName() + "_connected")));
        }
        Grates.VARIANTS.forEach((type, byColor) -> byColor.forEach((color, variant) -> {
            CTSpriteShiftEntry shift = CTSpriteShifter.getCT(AllCTTypes.OMNIDIRECTIONAL,
                    texture(color, type), texture(color, type + "_connected"));
            ConnectedTextureBehaviour behaviour = new ConnectedTextureBehaviour.Base() {
                @Override
                public CTSpriteShiftEntry getShift(BlockState state, Direction direction,
                                                   @Nullable TextureAtlasSprite sprite) {
                    if (sprite != null && sprite.contents().name().getPath().contains("/grate/wrap/")) {
                        return wraps.get(state.getValue(GrateBlock.WRAP));
                    }
                    return shift;
                }

                @Override
                public boolean connectsTo(BlockState state, BlockState other, BlockAndTintGetter reader,
                                          BlockPos pos, BlockPos otherPos, Direction face) {
                    return super.connectsTo(state, other, reader, pos, otherPos, face)
                            && state.getValue(GrateBlock.WRAP) == other.getValue(GrateBlock.WRAP);
                }
            };
            CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(
                    RegisteredObjectsHelper.getKeyOrThrow(variant.block().get()),
                    model -> new CTModel(model, behaviour));
            CreateClient.MODEL_SWAPPER.getCustomItemModels().register(
                    RegisteredObjectsHelper.getKeyOrThrow(variant.item().get()), GrateItemModel::new);
        }));
    }

    private static ResourceLocation texture(String color, String name) {
        return LoconauticsConstants.id("block/block/grate/" + color + "/" + name);
    }
}
