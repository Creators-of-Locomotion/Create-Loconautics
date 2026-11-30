package com.lycoris.loconautics.network.packets.seam;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.block.seam.Seam;
import com.lycoris.loconautics.content.block.seam.SeamClient;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SeamDeltaPacket(ResourceKey<Level> dim, Seam seam, boolean severed) implements CustomPacketPayload {
    public static final Type<SeamDeltaPacket> TYPE = new Type<>(LoconauticsConstants.id("seam_delta"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SeamDeltaPacket> STREAM_CODEC =
            StreamCodec.of(SeamDeltaPacket::encode, SeamDeltaPacket::decode);

    private static void encode(RegistryFriendlyByteBuf buf, SeamDeltaPacket packet) {
        buf.writeResourceKey(packet.dim);
        buf.writeLong(packet.seam.packedPos());
        buf.writeByte(packet.seam.axis());
        buf.writeBoolean(packet.severed);
    }

    private static SeamDeltaPacket decode(RegistryFriendlyByteBuf buf) {
        ResourceKey<Level> dim = buf.readResourceKey(Registries.DIMENSION);
        Seam seam = new Seam(buf.readLong(), buf.readByte());
        return new SeamDeltaPacket(dim, seam, buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SeamDeltaPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> SeamClient.put(packet.dim(), packet.seam(), packet.severed()));
    }
}
