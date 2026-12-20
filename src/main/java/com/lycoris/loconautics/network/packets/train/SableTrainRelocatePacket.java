package com.lycoris.loconautics.network.packets.train;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.common.sable.SubLevelData;
import com.lycoris.loconautics.config.LoconauticsConfig;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.portal.PortalTwins;
import com.lycoris.loconautics.trainphysics.rail.RailPick;
import com.lycoris.loconautics.trainphysics.spawn.SableTrainSpawner;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Vector3dc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = LoconauticsConstants.MOD_ID)
public record SableTrainRelocatePacket(UUID subLevelId, RailPick pick, Vec3 lookAngle)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SableTrainRelocatePacket> TYPE =
            new CustomPacketPayload.Type<>(LoconauticsConstants.id("sable_train_relocate"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SableTrainRelocatePacket> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeUUID(p.subLevelId());
                        RailPick.STREAM_CODEC.encode(buf, p.pick());
                        buf.writeDouble(p.lookAngle().x);
                        buf.writeDouble(p.lookAngle().y);
                        buf.writeDouble(p.lookAngle().z);
                    },
                    buf -> new SableTrainRelocatePacket(
                            buf.readUUID(),
                            RailPick.STREAM_CODEC.decode(buf),
                            new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()))
            );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static final int COOLDOWN_TICKS = 10;
    private static final Map<UUID, Integer> LAST_RELOCATE = new HashMap<>();

    public static void handle(SableTrainRelocatePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !mayRelocate(player, packet.lookAngle(), packet.pick().pos())
                    || !holdsRelocator(player)) {
                return;
            }
            if (onCooldown(player) || !trainInReach(player, packet.subLevelId())) {
                return;
            }
            SableTrainSpawner.relocate(player, packet.subLevelId(), packet.pick(), packet.lookAngle());
        });
    }

    private static boolean onCooldown(ServerPlayer player) {
        int now = player.server.getTickCount();
        Integer last = LAST_RELOCATE.put(player.getUUID(), now);
        return last != null && now - last < COOLDOWN_TICKS;
    }

    public static boolean mayRelocate(ServerPlayer player, Vec3 look, BlockPos pos) {
        return mayUseRelocator(player) && Double.isFinite(look.x) && Double.isFinite(look.y) && Double.isFinite(look.z)
                && player.level().isLoaded(pos);
    }

    public static boolean mayUseRelocator(Player player) {
        return player.isCreative() || !LoconauticsConfig.RELOCATOR_CREATIVE_ONLY.get();
    }

    public static boolean holdsRelocator(ServerPlayer player) {
        Item relocator = LoconauticsRegistries.CREATIVE_TRAIN_RELOCATOR.get();
        return player.getMainHandItem().is(relocator) || player.getOffhandItem().is(relocator);
    }

    public static boolean trainInReach(ServerPlayer player, UUID subLevelId) {
        UUID masterId = PortalTwins.masterOf(subLevelId);
        SableTrain train = SableTrainRegistry.bySubLevel(masterId != null ? masterId : subLevelId);
        if (train == null || train.level() != player.serverLevel()) {
            return false;
        }
        ServerSubLevel body = SubLevelData.resolve(train.level(), train.car().subLevelId());
        if (body == null) {
            return false;
        }
        double reach = AllConfigs.server().trains.maxTrackPlacementLength.get() * 2.0;
        Vector3dc bodyPos = body.logicalPose().position();
        return player.getEyePosition().distanceToSqr(bodyPos.x(), bodyPos.y(), bodyPos.z()) <= reach * reach;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player leaving = event.getEntity();
        LAST_RELOCATE.remove(leaving.getUUID());
    }
}
