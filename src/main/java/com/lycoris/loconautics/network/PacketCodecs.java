package com.lycoris.loconautics.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.InteractionHand;

public final class PacketCodecs {
    public static final StreamCodec<ByteBuf, InteractionHand> HAND = ByteBufCodecs.idMapper(
            ByIdMap.continuous(InteractionHand::ordinal, InteractionHand.values(), ByIdMap.OutOfBoundsStrategy.ZERO),
            InteractionHand::ordinal);

    private PacketCodecs() {}
}
