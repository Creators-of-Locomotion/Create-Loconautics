package com.lycoris.loconautics.content.block.seam;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.steelcable.SteelCableWrench;
import com.lycoris.loconautics.network.PacketTargets;
import com.lycoris.loconautics.network.packets.seam.SeamDeltaPacket;
import com.lycoris.loconautics.network.packets.seam.SeamSyncPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = LoconauticsConstants.MOD_ID)
public final class SeamToggles {
    // the vanilla click that follows a toggle must not reach the block
    private static final Map<UUID, BlockPos> SWALLOW = new HashMap<>();

    private SeamToggles() {}

    public static void toggle(ServerPlayer player, BlockPos pos, Direction dir) {
        SWALLOW.put(player.getUUID(), pos);
        ServerLevel level = player.serverLevel();
        BlockPos other = pos.relative(dir);
        if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos)
                || !SteelCableWrench.isWrench(player.getMainHandItem())
                || !PacketTargets.withinBlockReach(player, pos) || !level.isLoaded(other)
                || !level.getBlockState(other).is(level.getBlockState(pos).getBlock())) return;
        SeamData data = SeamData.get(level);
        Seam seam = Seam.of(pos, dir);
        boolean severed = !data.isSevered(seam);
        data.set(seam, severed);
        PacketDistributor.sendToPlayersInDimension(level, new SeamDeltaPacket(level.dimension(), seam, severed));
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.3f, severed ? 0.6f : 1.2f);
    }

    // runs on canceled clicks too, or a stale entry could swallow a later click
    @SubscribeEvent(receiveCanceled = true)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getPos().equals(SWALLOW.remove(player.getUUID()))) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    // seams are keyed by position, a new block starts joined
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        heal(event.getLevel(), event.getPos());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        heal(event.getLevel(), event.getPos());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplode(ExplosionEvent.Detonate event) {
        for (BlockPos pos : event.getAffectedBlocks()) {
            heal(event.getLevel(), pos);
        }
    }

    private static void heal(LevelAccessor accessor, BlockPos pos) {
        if (!(accessor instanceof ServerLevel level)) return;
        SeamData data = SeamData.get(level);
        if (data.seams().isEmpty()) return;
        for (Direction dir : Direction.values()) {
            Seam seam = Seam.of(pos, dir);
            if (data.set(seam, false)) {
                PacketDistributor.sendToPlayersInDimension(level, new SeamDeltaPacket(level.dimension(), seam, false));
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        sync(event.getEntity());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SWALLOW.remove(event.getEntity().getUUID());
    }

    private static void sync(Player player) {
        if (player instanceof ServerPlayer target) {
            ServerLevel level = target.serverLevel();
            PacketDistributor.sendToPlayer(target, new SeamSyncPacket(level.dimension(),
                    Set.copyOf(SeamData.get(level).seams())));
        }
    }

    public static void clear() {
        SWALLOW.clear();
    }
}
