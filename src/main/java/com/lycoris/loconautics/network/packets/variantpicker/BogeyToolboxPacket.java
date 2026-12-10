package com.lycoris.loconautics.network.packets.variantpicker;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.boiler.bogey.BoilerBogeyBlockEntity;
import com.lycoris.loconautics.content.boiler.bogey.BoilerBogeyMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record BogeyToolboxPacket(int action, int slot, boolean shift, int color) implements CustomPacketPayload {
    public static final int RETRIEVE = 1;
    public static final int GAUGE = 2;
    public static final int COLOR = 3;
    public static final int INSERT = 4;

    public static final CustomPacketPayload.Type<BogeyToolboxPacket> TYPE =
            new CustomPacketPayload.Type<>(LoconauticsConstants.id("bogey_toolbox"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BogeyToolboxPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, BogeyToolboxPacket::action,
                    ByteBufCodecs.VAR_INT, BogeyToolboxPacket::slot,
                    ByteBufCodecs.BOOL, BogeyToolboxPacket::shift,
                    ByteBufCodecs.VAR_INT, BogeyToolboxPacket::color,
                    BogeyToolboxPacket::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BogeyToolboxPacket packet, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        context.enqueueWork(() -> {
            if (!(player.containerMenu instanceof BoilerBogeyMenu menu)) return;
            if (!player.mayBuild() || !menu.stillValid(player)) return;
            BoilerBogeyBlockEntity bogey = menu.bogey();
            if (bogey == null) return;
            switch (packet.action()) {
                case COLOR -> {
                    if (packet.slot() >= 0 && packet.slot() < BoilerBogeyMenu.SLOT_PIECES.length) {
                        bogey.toolboxColor(packet.slot(), packet.color());
                    }
                }
                case INSERT -> bogey.toolboxInsert(player, packet.slot());
                case RETRIEVE -> bogey.retrieveAll(player);
                case GAUGE -> bogey.cycleGauge();
                default -> {
                }
            }
        });
    }
}
