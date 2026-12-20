package com.lycoris.loconautics.network.packets.train;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.relocator.RelocatorItemData;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.lycoris.loconautics.trainphysics.rail.RailPick;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.lycoris.loconautics.trainphysics.spawn.TrainStructures;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = LoconauticsConstants.MOD_ID)
public record RelocatePreviewPacket(boolean stored, boolean offHand, UUID subLevelId, RailPick pick, Vec3 lookAngle)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<RelocatePreviewPacket> TYPE =
            new CustomPacketPayload.Type<>(LoconauticsConstants.id("relocate_preview"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RelocatePreviewPacket> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBoolean(p.stored());
                        buf.writeBoolean(p.offHand());
                        buf.writeUUID(p.subLevelId());
                        RailPick.STREAM_CODEC.encode(buf, p.pick());
                        buf.writeDouble(p.lookAngle().x);
                        buf.writeDouble(p.lookAngle().y);
                        buf.writeDouble(p.lookAngle().z);
                    },
                    buf -> new RelocatePreviewPacket(
                            buf.readBoolean(),
                            buf.readBoolean(),
                            buf.readUUID(),
                            RailPick.STREAM_CODEC.decode(buf),
                            new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble())));

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private record ParsedStructures(CustomData source, List<CompoundTag> structures) {
    }

    private static final Map<UUID, Integer> LAST_ANSWER = new HashMap<>();
    private static final Map<UUID, ParsedStructures> PARSED = new HashMap<>();

    public static void handle(RelocatePreviewPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !SableTrainRelocatePacket.mayRelocate(player, packet.lookAngle(), packet.pick().pos())
                    || !holdsTool(player, packet)) {
                return;
            }
            if (onCooldown(player)) {
                return;
            }
            boolean blocked = SableTrainSpawner.withinRelocateReach(player, packet.pick().pos())
                    && blockedByTrain(player, packet);
            PacketDistributor.sendToPlayer(player, new RelocatePreviewResultPacket(packet.pick(), blocked));
        });
    }

    private static boolean onCooldown(ServerPlayer player) {
        int now = player.server.getTickCount();
        Integer last = LAST_ANSWER.put(player.getUUID(), now);
        return last != null && last == now;
    }

    private static ItemStack storedStack(ServerPlayer player, RelocatePreviewPacket packet) {
        return player.getItemInHand(packet.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
    }

    private static boolean holdsTool(ServerPlayer player, RelocatePreviewPacket packet) {
        return packet.stored()
                ? storedStack(player, packet).is(LoconauticsRegistries.CREATIVE_TRAIN_RELOCATOR.get())
                : SableTrainRelocatePacket.holdsRelocator(player);
    }

    private static boolean blockedByTrain(ServerPlayer player, RelocatePreviewPacket packet) {
        if (!packet.stored()) {
            return !SableTrainRelocatePacket.trainInReach(player, packet.subLevelId())
                    || SableTrainSpawner.relocationBlockedByTrain(player, packet.subLevelId(), packet.pick(),
                    packet.lookAngle());
        }
        List<CompoundTag> structures = storedStructures(player, storedStack(player, packet));
        return structures != null && !structures.isEmpty()
                && TrainStructures.blockedByTrain(player.serverLevel(), structures, packet.pick(), packet.lookAngle());
    }

    @Nullable
    private static List<CompoundTag> storedStructures(ServerPlayer player, ItemStack stack) {
        CustomData source = stack.get(DataComponents.CUSTOM_DATA);
        if (source == null) {
            PARSED.remove(player.getUUID());
            return null;
        }
        ParsedStructures cached = PARSED.get(player.getUUID());
        if (cached != null && cached.source() == source) {
            return cached.structures();
        }
        CompoundTag data = RelocatorItemData.read(stack);
        if (data == null || !RelocatorItemData.isStored(data)) {
            PARSED.remove(player.getUUID());
            return null;
        }
        List<CompoundTag> structures = RelocatorItemData.structures(data);
        if (TrainStructures.refuseForged(structures) != null) {
            structures = List.of();
        }
        PARSED.put(player.getUUID(), new ParsedStructures(source, structures));
        return structures;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player leaving = event.getEntity();
        LAST_ANSWER.remove(leaving.getUUID());
        PARSED.remove(leaving.getUUID());
    }
}
