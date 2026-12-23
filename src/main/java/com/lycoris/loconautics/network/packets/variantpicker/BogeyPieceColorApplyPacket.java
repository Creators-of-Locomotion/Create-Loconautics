package com.lycoris.loconautics.network.packets.variantpicker;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.network.PacketCodecs;
import com.lycoris.loconautics.content.boiler.bogey.BogeyPieceItem;
import com.lycoris.loconautics.content.boiler.bogey.BogeyPieces;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record BogeyPieceColorApplyPacket(InteractionHand hand, String color) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<BogeyPieceColorApplyPacket> TYPE =
            new CustomPacketPayload.Type<>(LoconauticsConstants.id("bogey_piece_color_apply"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BogeyPieceColorApplyPacket> STREAM_CODEC =
            StreamCodec.composite(
                    PacketCodecs.HAND, BogeyPieceColorApplyPacket::hand,
                    ByteBufCodecs.stringUtf8(LoconauticsConstants.BOGEY_COLOR_MAX), BogeyPieceColorApplyPacket::color,
                    BogeyPieceColorApplyPacket::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BogeyPieceColorApplyPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        context.enqueueWork(() -> {
            ItemStack held = player.getItemInHand(packet.hand());
            if (!(held.getItem() instanceof BogeyPieceItem current)) return;
            if (packet.color().equals(current.color()) || !BogeyPieces.COLORS.contains(packet.color())) return;
            player.setItemInHand(packet.hand(),
                    new ItemStack(BogeyPieces.item(current.piece(), packet.color()), held.getCount()));
        });
    }
}
