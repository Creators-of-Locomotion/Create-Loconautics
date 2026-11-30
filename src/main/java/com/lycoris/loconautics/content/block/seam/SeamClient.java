package com.lycoris.loconautics.content.block.seam;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.compat.Mods;
import com.lycoris.loconautics.content.steelcable.SteelCableWrench;
import com.lycoris.loconautics.mixin.client.ct.BakedModelWrapperAccessor;
import com.lycoris.loconautics.mixin.client.ct.CTModelAccessor;
import com.lycoris.loconautics.network.packets.seam.SeamTogglePacket;
import com.simibubi.create.CreateClient;
import com.simibubi.create.content.contraptions.chassis.LinearChassisBlock;
import com.simibubi.create.content.fluids.tank.FluidTankCTBehaviour;
import com.simibubi.create.content.kinetics.crafter.CrafterCTBehaviour;
import com.simibubi.create.content.logistics.tunnel.BrassTunnelCTBehaviour;
import com.simibubi.create.content.logistics.vault.ItemVaultCTBehaviour;
import com.simibubi.create.foundation.block.connected.CTModel;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBox;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = LoconauticsConstants.MOD_ID, value = Dist.CLIENT)
public final class SeamClient {
    private static final double EDGE_BAND = 0.625;
    private static final TagKey<Block> LOCOMETAL =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("railways", "locometal"));
    // their seams show machine links, not looks
    private static final Set<Class<?>> LINKED = Set.of(FluidTankCTBehaviour.class, ItemVaultCTBehaviour.class,
            CrafterCTBehaviour.class, BrassTunnelCTBehaviour.class, LinearChassisBlock.ChassisCTBehaviour.class);

    // read from the chunk build threads
    private static final Set<Seam> SEAMS = ConcurrentHashMap.newKeySet();
    @Nullable
    private static volatile ResourceKey<Level> dimension;

    private SeamClient() {}

    public static void replaceAll(ResourceKey<Level> dim, Set<Seam> seams) {
        List<Seam> old = List.copyOf(SEAMS);
        SEAMS.clear();
        SEAMS.addAll(seams);
        dimension = dim;
        old.forEach(SeamClient::rebuild);
        seams.forEach(SeamClient::rebuild);
    }

    public static void put(ResourceKey<Level> dim, Seam seam, boolean severed) {
        if (!dim.equals(dimension)) return;
        if (severed ? SEAMS.add(seam) : SEAMS.remove(seam)) rebuild(seam);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        SEAMS.clear();
        dimension = null;
    }

    // corners are only tested once both sides connect
    public static boolean cuts(BlockAndTintGetter reader, BlockPos pos, @Nullable Direction across,
                               @Nullable Direction along) {
        if (SEAMS.isEmpty()) return false;
        Level level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != dimension) return false;
        // ponder and contraption levels use other positions
        if (reader instanceof Level other && other != level) return false;
        if (across == null) return along != null && severed(pos, along);
        if (along == null) return severed(pos, across);
        return severed(pos.relative(across), along) || severed(pos.relative(along), across);
    }

    private static boolean severed(BlockPos pos, Direction dir) {
        return SEAMS.contains(Seam.of(pos, dir));
    }

    // corner tiles read diagonal neighbors
    private static void rebuild(Seam seam) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer == null) return;
        BlockPos low = seam.pos();
        BlockPos high = low.relative(seam.positive());
        mc.levelRenderer.setBlocksDirty(low.getX() - 1, low.getY() - 1, low.getZ() - 1,
                high.getX() + 1, high.getY() + 1, high.getZ() + 1);
    }

    @Nullable
    private static ConnectedTextureBehaviour behaviour(BlockState state) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        while (model instanceof BakedModelWrapper<?> wrapper) {
            if (model instanceof CTModel ct) return ((CTModelAccessor) ct).loconautics$behaviour();
            model = ((BakedModelWrapperAccessor) wrapper).loconautics$original();
        }
        return null;
    }

    // hullsteel cuts these with its own data
    private static boolean severable(BlockState state) {
        if (Mods.HULLSTEEL.isLoaded() && (state.is(LOCOMETAL)
                || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(Mods.HULLSTEEL.id()))) {
            return false;
        }
        ConnectedTextureBehaviour behaviour = behaviour(state);
        return behaviour != null && !LINKED.contains(behaviour.getClass());
    }

    private static boolean joined(Level level, BlockPos pos, BlockState state, Direction dir) {
        return level.getBlockState(pos.relative(dir)).is(state.getBlock());
    }

    @Nullable
    private static BlockHitResult target(LocalPlayer player) {
        if (player.isShiftKeyDown() || player.isSpectator()
                || !SteelCableWrench.isWrench(player.getMainHandItem())) return null;
        return Minecraft.getInstance().hitResult instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    // lets a mod with its own seams cancel first
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
                || target(player) == null) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        Direction dir = Seam.aimed(pos, event.getHitVec().getDirection(), event.getHitVec().getLocation());
        if (dir == null || !joined(level, pos, state, dir) || !severable(state)) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        PacketDistributor.sendToServer(new SeamTogglePacket(pos, dir));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        BlockHitResult hit = mc.player == null || level == null || mc.screen != null ? null : target(mc.player);
        if (hit == null) return;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        Direction face = hit.getDirection();
        Vec3 local = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        Direction closest = null;
        double best = Double.MAX_VALUE;
        for (Direction dir : Direction.values()) {
            if (dir.getAxis() == face.getAxis() || !joined(level, pos, state, dir)) continue;
            double distance = Vec3.atLowerCornerOf(dir.getNormal()).distanceTo(local);
            if (distance < best) {
                best = distance;
                closest = dir;
            }
        }
        if (closest == null || !severable(state)) return;

        boolean aimed = closest == Seam.aimed(pos, face, hit.getLocation());
        Vec3 offset = Vec3.atLowerCornerOf(closest.getNormal()).scale(0.5)
                .add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.469))
                .add(0.5, 0.5, 0.5);
        ValueBox box = new ValueBox(CommonComponents.EMPTY, edgeBox(pos, closest), pos)
                .passive(!aimed)
                .transform(new EdgeTransform(offset))
                .wideOutline();
        Outliner.getInstance().showOutline("loconautics:seam_edge", box).highlightFace(face);
        if (!aimed) return;
        boolean cut = level.dimension() == dimension && severed(pos, closest);
        List<MutableComponent> tip = List.of(Component.translatable("loconautics.seam.title"),
                Component.translatable(cut ? "loconautics.seam.rejoin" : "loconautics.seam.sever"));
        CreateClient.VALUE_SETTINGS_HANDLER.showHoverTip(tip);
    }

    private static AABB edgeBox(BlockPos pos, Direction dir) {
        double x = Math.abs(dir.getStepX()) * EDGE_BAND;
        double y = Math.abs(dir.getStepY()) * EDGE_BAND;
        double z = Math.abs(dir.getStepZ()) * EDGE_BAND;
        return new AABB(pos).contract(x, y, z)
                .move(x / 2 + dir.getStepX() / 2.0, y / 2 + dir.getStepY() / 2.0, z / 2 + dir.getStepZ() / 2.0)
                .inflate(1 / 256.0);
    }

    private static final class EdgeTransform extends ValueBoxTransform.Sided {
        private final Vec3 offset;

        private EdgeTransform(Vec3 offset) {
            this.offset = offset;
        }

        @Override
        protected Vec3 getSouthLocation() {
            return Vec3.ZERO;
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            return offset;
        }
    }
}
