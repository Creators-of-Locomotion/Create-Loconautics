package com.lycoris.loconautics.network.packets.controls;

import com.lycoris.loconautics.content.controls.panel.PanelTarget;
import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.controls.panel.target.PanelSignals;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PanelSignalPacket(PanelTarget target, int value) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<PanelSignalPacket> TYPE =
            new CustomPacketPayload.Type<>(LoconauticsConstants.id("panel_signal"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PanelSignalPacket> STREAM_CODEC =
            StreamCodec.composite(
                    PanelTarget.STREAM_CODEC, PanelSignalPacket::target,
                    ByteBufCodecs.VAR_INT, PanelSignalPacket::value,
                    PanelSignalPacket::new
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PanelSignalPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> PanelSignals.setClient(
                packet.target(), packet.value(), context.player().level().getGameTime()));
    }
}
