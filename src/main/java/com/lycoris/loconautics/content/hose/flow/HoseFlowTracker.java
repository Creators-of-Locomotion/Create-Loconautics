package com.lycoris.loconautics.content.hose.flow;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.network.packets.attachment.HoseFlowPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = LoconauticsConstants.MOD_ID)
public final class HoseFlowTracker {

    private static final long LINGER_TICKS = 4;
    private static final long RESEND_TICKS = 40;
    private static final HoseFlowPacket EMPTY = new HoseFlowPacket(List.of(), List.of());

    private record Mark(long tick, boolean forward) {
    }

    private static final Map<ResourceKey<Level>, Map<UUID, Mark>> MARKS = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, HoseFlowPacket> LAST_SENT = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Long> LAST_SENT_TICK = new ConcurrentHashMap<>();

    private HoseFlowTracker() {
    }

    public static void mark(Level level, UUID strandId, boolean forward) {
        MARKS.computeIfAbsent(level.dimension(), dimension -> new ConcurrentHashMap<>())
                .put(strandId, new Mark(level.getGameTime(), forward));
    }

    public static void clear() {
        MARKS.clear();
        LAST_SENT.clear();
        LAST_SENT_TICK.clear();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            Map<UUID, Mark> marks = MARKS.get(level.dimension());
            HoseFlowPacket lastSent = LAST_SENT.getOrDefault(level.dimension(), EMPTY);
            if (marks == null && lastSent == EMPTY) {
                continue;
            }
            long now = level.getGameTime();
            List<UUID> forward = new ArrayList<>();
            List<UUID> backward = new ArrayList<>();
            if (marks != null) {
                marks.entrySet().removeIf(e -> now - e.getValue().tick() > LINGER_TICKS);
                for (Map.Entry<UUID, Mark> e : marks.entrySet()) {
                    (e.getValue().forward() ? forward : backward).add(e.getKey());
                }
            }
            boolean changed = !sameIds(forward, lastSent.forward()) || !sameIds(backward, lastSent.backward());
            boolean resendDue = now - LAST_SENT_TICK.getOrDefault(level.dimension(), 0L) >= RESEND_TICKS;
            if (changed || resendDue && lastSent != EMPTY) {
                HoseFlowPacket packet = new HoseFlowPacket(forward, backward);
                LAST_SENT.put(level.dimension(), forward.isEmpty() && backward.isEmpty() ? EMPTY : packet);
                LAST_SENT_TICK.put(level.dimension(), now);
                PacketDistributor.sendToPlayersInDimension(level, packet);
            }
        }
    }

    private static boolean sameIds(List<UUID> a, List<UUID> b) {
        return a.size() == b.size() && new HashSet<>(a).equals(new HashSet<>(b));
    }
}
