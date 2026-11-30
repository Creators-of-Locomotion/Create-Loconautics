package com.lycoris.loconautics.network.packets.seam;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.block.seam.SeamToggles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SeamTogglePacket(BlockPos pos, Direction dir) implements CustomPacketPayload {
    public static final Type<SeamTogglePacket> TYPE = new Type<>(LoconauticsConstants.id("seam_toggle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SeamTogglePacket> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SeamTogglePacket::pos,
            Direction.STREAM_CODEC, SeamTogglePacket::dir,
            SeamTogglePacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SeamTogglePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                SeamToggles.toggle(player, packet.pos(), packet.dir());
            }
        });
    }
}
