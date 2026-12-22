package com.lycoris.loconautics.trainphysics.state;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.config.LoconauticsConfig;
import com.lycoris.loconautics.content.schedule.SableScheduleRuntime;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.trainphysics.SableTrain.StationState;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.station.GlobalStation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.lycoris.loconautics.foundation.LogFormat.shortId;


public final class StationChunkTickets {

    public static final int RADIUS_CHUNKS = 1;

    public static final int MAX_DWELL_TICKS = 6000;

    private static final int MAX_CONSIST_CHUNKS = 96;

    private static final long CONSIST_LINGER_TICKS = 100L;

    private static final Map<UUID, Held> HELD = new HashMap<>();

    private static final Set<UUID> CAPPED = new HashSet<>();

    private static final Map<UUID, ConsistHold> CONSIST_HELD = new HashMap<>();

    private static final Set<UUID> CONSIST_OVER_CAP = new HashSet<>();

    private static final int MAX_WHY_LINES = 300;

    private static int why;

    private static TicketController controller;

    private record Held(ServerLevel level, ChunkPos center, long sinceTick, Set<ChunkPos> chunks) {}

    private record ConsistHold(ServerLevel level, Set<ChunkPos> chunks, long lastNear, long tickedAt) {}

    private record ChunkKey(ServerLevel level, long chunk) {}

    private StationChunkTickets() {
    }

    public static void register(RegisterTicketControllersEvent event) {
        controller = new TicketController(LoconauticsConstants.id("station_dwell"),
                (level, helper) -> {
                    for (UUID owner : helper.getEntityTickets().keySet()) {
                        helper.removeAllTickets(owner);
                    }
                });
        event.register(controller);
    }

    public static void update(SableTrain train) {
        holdConsist(train);
        BlockPos ghostHold = TrainResidency.ghostHoldAnchor(train);
        BlockPos anchor = ghostHold != null ? ghostHold : stationAnchorIfEnabled(train);
        if (anchor == null) {
            CAPPED.remove(train.id());
            if (holdChainAfterEmbody(train)) {
                return;
            }
            release(train.id(), "nothing left to hold chunks for");
            return;
        }
        if (train.isGhost() && TrainResidency.pullBlocked(train)) {
            release(train.id(), "sable flapped this body");
            return;
        }
        if (ghostHold != null) {
            boolean lost = TrainResidency.bodyLost(train);
            if (!lost) {
                CAPPED.remove(train.id());
            } else if (CAPPED.contains(train.id())) {
                return;
            }
            acquire(train, new ChunkPos(anchor), lost);
            return;
        }
        if (CAPPED.contains(train.id())) {
            return;
        }
        acquire(train, new ChunkPos(anchor), true);
        holdChainAfterEmbody(train);
    }

    private static void holdConsist(SableTrain train) {
        if (controller == null) {
            return;
        }
        Train shadow = CreateTrainShadow.of(train.id());
        List<SableTrain> cars = shadow == null ? List.of() : CreateTrainShadow.carsOf(shadow);
        if (cars.isEmpty() || cars.get(0) != train) {
            return;
        }
        UUID key = shadow.id;
        ServerLevel level = train.level();
        long now = level.getGameTime();
        ConsistHold held = CONSIST_HELD.get(key);
        if (held != null && held.level() != level) {
            releaseConsist(key, "level changed");
            held = null;
        }
        int radius = level.getServer().getPlayerList().getSimulationDistance();
        Set<ChunkPos> chunks = new HashSet<>();
        boolean near = false;
        for (SableTrain car : cars) {
            Vector3d cursor = car.level() == level ? TrainResidency.railCursor(car.car()) : null;
            if (cursor == null || TrainResidency.inPlotGrid(level, cursor)) {
                continue;
            }
            ChunkPos center = new ChunkPos(BlockPos.containing(cursor.x, cursor.y, cursor.z));
            near |= playerNear(level, center, radius);
            forEachChunk(center, (cx, cz) -> chunks.add(new ChunkPos(cx, cz)));
        }
        boolean keep = cars.size() >= 2 && (near || held != null && now - held.lastNear() <= CONSIST_LINGER_TICKS);
        if (!keep) {
            CONSIST_OVER_CAP.remove(key);
            if (held != null) {
                releaseConsist(key, "no player near the consist");
            }
            return;
        }
        if (chunks.size() > MAX_CONSIST_CHUNKS) {
            if (CONSIST_OVER_CAP.add(key)) {
                LoconauticsConstants.TRACE.warn("[consisthold] consist={} needs {} chunks, over the cap of {}, not held",
                        shortId(key), chunks.size(), MAX_CONSIST_CHUNKS);
            }
            if (held != null) {
                releaseConsist(key, "over the chunk cap");
            }
            return;
        }
        CONSIST_OVER_CAP.remove(key);
        Set<ChunkPos> before = held == null ? Set.of() : held.chunks();
        for (ChunkPos pos : chunks) {
            if (!before.contains(pos)) {
                controller.forceChunk(level, key, pos.x, pos.z, true, true);
            }
        }
        for (ChunkPos pos : before) {
            if (!chunks.contains(pos)) {
                controller.forceChunk(level, key, pos.x, pos.z, false, true);
            }
        }
        if (held == null) {
            LoconauticsConstants.TRACE.info("[consisthold] start consist={} cars={} chunks={}", shortId(key), cars.size(),
                    chunks.size());
        }
        CONSIST_HELD.put(key, new ConsistHold(level, chunks, near ? now : held.lastNear(), now));
    }

    private static boolean playerNear(ServerLevel level, ChunkPos chunk, int radius) {
        for (ServerPlayer player : level.players()) {
            if (player.chunkPosition().getChessboardDistance(chunk) <= radius) {
                return true;
            }
        }
        return false;
    }

    private static void releaseConsist(UUID key, String reason) {
        ConsistHold held = CONSIST_HELD.remove(key);
        if (held == null) {
            return;
        }
        LoconauticsConstants.TRACE.info("[consisthold] release consist={} reason={} chunks={}", shortId(key), reason,
                held.chunks().size());
        if (controller == null) {
            return;
        }
        for (ChunkPos pos : held.chunks()) {
            controller.forceChunk(held.level(), key, pos.x, pos.z, false, true);
        }
    }

    private static boolean holdChainAfterEmbody(SableTrain train) {
        if (!TrainResidency.embodiedWithin(train, TrainResidency.EMBODY_GRACE_TICKS) || controller == null) {
            return false;
        }
        Set<ChunkPos> need = TrainResidency.chainChunks(train);
        if (need.isEmpty()) {
            return false;
        }
        ServerLevel level = train.level();
        Held held = HELD.get(train.id());
        Set<ChunkPos> chunks = new HashSet<>(need);
        ChunkPos center = held == null ? need.iterator().next() : held.center();
        long since = level.getGameTime();
        if (held != null && held.level() == level) {
            chunks.addAll(held.chunks());
            since = held.sinceTick();
        } else if (held != null) {
            release(train.id(), "level changed");
        }
        Set<ChunkPos> already = held != null && held.level() == level ? held.chunks() : Set.of();
        for (ChunkPos pos : chunks) {
            if (!already.contains(pos)) {
                controller.forceChunk(level, train.id(), pos.x, pos.z, true, true);
            }
        }
        HELD.put(train.id(), new Held(level, center, since, chunks));
        if (held == null) {
            logWhy("grace hold", train, chunks);
        }
        return true;
    }

    public static void clearCap(UUID trainId) {
        CAPPED.remove(trainId);
    }

    public static void release(UUID trainId, String reason) {
        Held held = HELD.remove(trainId);
        if (held == null) {
            return;
        }
        if (why < MAX_WHY_LINES) {
            why++;
            LoconauticsConstants.LOGGER.info("[thrashwhy] release train={} reason={} chunks={}", shortId(trainId),
                    reason, held.chunks().size());
        }
        dropTickets(trainId, held);
    }

    public static void releaseAll() {
        for (Map.Entry<UUID, Held> entry : new HashMap<>(HELD).entrySet()) {
            dropTickets(entry.getKey(), entry.getValue());
        }
        for (UUID key : new HashSet<>(CONSIST_HELD.keySet())) {
            releaseConsist(key, "all released");
        }
        CONSIST_OVER_CAP.clear();
        HELD.clear();
        CAPPED.clear();
    }

    public static void retain(Set<UUID> live) {
        CAPPED.retainAll(live);
        for (UUID id : new HashMap<>(HELD).keySet()) {
            if (live.contains(id)) {
                continue;
            }
            release(id, "train is gone");
        }
        for (Map.Entry<UUID, ConsistHold> entry : new HashMap<>(CONSIST_HELD).entrySet()) {
            ConsistHold held = entry.getValue();
            if (held.level().getGameTime() - held.tickedAt() > CONSIST_LINGER_TICKS) {
                releaseConsist(entry.getKey(), "consist is gone");
            }
        }
    }

    public static String describe(SableTrain train) {
        Held held = HELD.get(train.id());
        if (held == null) {
            if (!LoconauticsConfig.STATION_LOAD_CHUNKS.get()) {
                return "station chunk loading is off";
            }
            if (waitsForStationUnloaded(train)) {
                return "no station ticket, the schedule waits for the station to unload";
            }
            return CAPPED.contains(train.id()) ? "station ticket capped out" : "no station ticket";
        }
        return "holding " + held.chunks().size() + " chunks at " + held.center();
    }

    public static String summary() {
        Set<ChunkKey> chunks = new HashSet<>();
        for (Held held : HELD.values()) {
            for (ChunkPos pos : held.chunks()) {
                chunks.add(new ChunkKey(held.level(), pos.toLong()));
            }
        }
        return HELD.size() + " train(s) holding station chunks, " + chunks.size() + " distinct chunk(s) pinned, "
                + CAPPED.size() + " capped out";
    }

    private static void dropTickets(UUID trainId, Held held) {
        if (controller == null) {
            return;
        }
        for (ChunkPos pos : held.chunks()) {
            controller.forceChunk(held.level(), trainId, pos.x, pos.z, false, true);
        }
    }

    private static void acquire(SableTrain train, ChunkPos center, boolean capped) {
        ServerLevel level = train.level();
        Held held = HELD.get(train.id());
        long now = level.getGameTime();
        if (held != null && held.center().equals(center) && held.level() == level) {
            if (capped && now - held.sinceTick() > MAX_DWELL_TICKS) {
                CAPPED.add(train.id());
                release(train.id(), "dwell cap of " + MAX_DWELL_TICKS + " ticks reached");
                LoconauticsConstants.LOGGER.info("[ghostedge] chunk hold capped train={} ticks={} ghost={}",
                        shortId(train.id()), now - held.sinceTick(), train.isGhost());
            }
            return;
        }
        if (held != null) {
            release(train.id(), "station moved");
        }
        if (controller == null) {
            return;
        }
        Set<ChunkPos> chunks = new HashSet<>();
        forEachChunk(center, (cx, cz) -> {
            controller.forceChunk(level, train.id(), cx, cz, true, true);
            chunks.add(new ChunkPos(cx, cz));
        });
        HELD.put(train.id(), new Held(level, center, now, chunks));
        logWhy(train.isGhost() ? "ghost station hold" : "station hold", train, chunks);
    }

    private static void logWhy(String what, SableTrain train, Set<ChunkPos> chunks) {
        if (why >= MAX_WHY_LINES) {
            return;
        }
        why++;
        LoconauticsConstants.LOGGER.info("[thrashwhy] {} train={} ghost={} stationState={} scheduleHold={} chunks={}",
                what, shortId(train.id()), train.isGhost(), train.stationState(), train.scheduleHold(), chunks);
    }

    private static BlockPos stationAnchorIfEnabled(SableTrain train) {
        return LoconauticsConfig.STATION_LOAD_CHUNKS.get() ? stationAnchor(train) : null;
    }

    private static BlockPos stationAnchor(SableTrain train) {
        if (train.stationState() != StationState.STOPPED && !train.scheduleHold()) {
            return null;
        }
        if (waitsForStationUnloaded(train)) {
            return null;
        }
        GlobalStation station = train.stoppedAt();
        return station == null ? null : station.getBlockEntityPos();
    }

    private static boolean waitsForStationUnloaded(SableTrain train) {
        SableScheduleRuntime runtime = SableScheduleRuntime.forConsist(train);
        return runtime != null && runtime.waitsForStationUnloaded();
    }

    private static void forEachChunk(ChunkPos center, ChunkAction action) {
        for (int cx = center.x - RADIUS_CHUNKS; cx <= center.x + RADIUS_CHUNKS; cx++) {
            for (int cz = center.z - RADIUS_CHUNKS; cz <= center.z + RADIUS_CHUNKS; cz++) {
                action.run(cx, cz);
            }
        }
    }

    @FunctionalInterface
    private interface ChunkAction {
        void run(int chunkX, int chunkZ);
    }
}
