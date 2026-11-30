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

import java.util.HashSet;
import java.util.Set;

public record SeamSyncPacket(ResourceKey<Level> dim, Set<Seam> seams) implements CustomPacketPayload {
    public static final Type<SeamSyncPacket> TYPE = new Type<>(LoconauticsConstants.id("seam_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SeamSyncPacket> STREAM_CODEC =
            StreamCodec.of(SeamSyncPacket::encode, SeamSyncPacket::decode);

    private static void encode(RegistryFriendlyByteBuf buf, SeamSyncPacket packet) {
        buf.writeResourceKey(packet.dim);
        buf.writeVarInt(packet.seams.size());
        for (Seam seam : packet.seams) {
            buf.writeLong(seam.packedPos());
            buf.writeByte(seam.axis());
        }
    }

    private static SeamSyncPacket decode(RegistryFriendlyByteBuf buf) {
        ResourceKey<Level> dim = buf.readResourceKey(Registries.DIMENSION);
        int count = buf.readVarInt();
        Set<Seam> seams = new HashSet<>();
        for (int i = 0; i < count; i++) {
            Seam seam = Seam.read(buf.readLong(), buf.readByte());
            if (seam != null) seams.add(seam);
        }
        return new SeamSyncPacket(dim, seams);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SeamSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> SeamClient.replaceAll(packet.dim(), packet.seams()));
    }
}
