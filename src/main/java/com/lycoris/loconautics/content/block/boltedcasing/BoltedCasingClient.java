package com.lycoris.loconautics.content.block.boltedcasing;

import com.lycoris.loconautics.LoconauticsConstants;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.decoration.encasing.CasingConnectivity;
import com.simibubi.create.content.decoration.encasing.EncasedCTBehaviour;
import com.simibubi.create.content.fluids.PipeAttachmentModel;
import com.simibubi.create.content.fluids.pipes.EncasedPipeBlock;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedCogCTBehaviour;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedCogwheelBlock;
import com.simibubi.create.content.kinetics.simpleRelays.encased.EncasedShaftBlock;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.CTType;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.registry.RegisteredObjectsHelper;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class BoltedCasingClient {
    private BoltedCasingClient() {}

    public static void register() {
        BoltedCasings.VARIANTS.forEach(BoltedCasingClient::register);
    }

    private static void register(String color, BoltedCasings.Variant variant) {
        CTSpriteShiftEntry casing = shift(AllCTTypes.OMNIDIRECTIONAL, color, "casing");
        Couple<CTSpriteShiftEntry> sides = Couple.create(
                shift(AllCTTypes.VERTICAL, color, "cogwheel_side"),
                shift(AllCTTypes.HORIZONTAL, color, "cogwheel_side"));

        CasingConnectivity cc = CreateClient.CASING_CONNECTIVITY;
        cc.makeCasing(variant.casing().get(), casing);
        cc.make(variant.shaft().get(), casing, (s, f) -> f.getAxis() != s.getValue(EncasedShaftBlock.AXIS));
        cc.make(variant.cogwheel().get(), casing, BoltedCasingClient::cogSideConnects);
        cc.make(variant.largeCogwheel().get(), casing, BoltedCasingClient::cogSideConnects);
        cc.make(variant.pipe().get(), casing,
                (s, f) -> !s.getValue(EncasedPipeBlock.FACING_TO_PROPERTY_MAP.get(f)));

        connect(variant.casing().get(), new EncasedCTBehaviour(casing));
        connect(variant.shaft().get(), new EncasedCTBehaviour(casing));
        connect(variant.cogwheel().get(), new EncasedCogCTBehaviour(casing, sides));
        connect(variant.largeCogwheel().get(), new EncasedCogCTBehaviour(casing));
        connect(variant.pipe().get(), new EncasedCTBehaviour(casing));
        CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(
                RegisteredObjectsHelper.getKeyOrThrow(variant.pipe().get()), PipeAttachmentModel::withAO);

        ItemBlockRenderTypes.setRenderLayer(variant.cogwheel().get(), RenderType.cutoutMipped());
        ItemBlockRenderTypes.setRenderLayer(variant.largeCogwheel().get(), RenderType.cutoutMipped());
    }

    private static boolean cogSideConnects(BlockState state, Direction face) {
        return face.getAxis() == state.getValue(EncasedCogwheelBlock.AXIS)
                && !state.getValue(face.getAxisDirection() == AxisDirection.POSITIVE
                        ? EncasedCogwheelBlock.TOP_SHAFT
                        : EncasedCogwheelBlock.BOTTOM_SHAFT);
    }

    private static ResourceLocation texture(String color, String name) {
        return LoconauticsConstants.id("block/block/boltedcasing/" + color + "/" + name);
    }

    private static CTSpriteShiftEntry shift(CTType type, String color, String name) {
        return CTSpriteShifter.getCT(type, texture(color, name), texture(color, name + "_connected"));
    }

    private static void connect(Block block, ConnectedTextureBehaviour behaviour) {
        CreateClient.MODEL_SWAPPER.getCustomBlockModels().register(
                RegisteredObjectsHelper.getKeyOrThrow(block), model -> new CTModel(model, behaviour));
    }
}
