package com.lycoris.loconautics.trainphysics.spawn;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.analogcontroller.AnalogControllerBlockEntity;
import com.lycoris.loconautics.content.bearingaxle.BearingAxleBlock;
import com.lycoris.loconautics.content.bearingaxle.BearingAxleBlockEntity;
import com.lycoris.loconautics.content.transmission.TransmissionBlockEntity;
import com.lycoris.loconautics.registry.LoconauticsRegistries;
import com.lycoris.loconautics.network.packets.train.SableTrainSyncPacket;
import com.lycoris.loconautics.trainphysics.SableTrain;
import com.lycoris.loconautics.common.sable.SubLevelData;
import com.lycoris.loconautics.trainphysics.TrainLength;
import com.lycoris.loconautics.trainphysics.drive.SableTrainDriver;
import com.lycoris.loconautics.trainphysics.rail.RailFollower;
import com.lycoris.loconautics.trainphysics.rail.RailPick;
import com.lycoris.loconautics.trainphysics.state.SableTrainPersistence;
import com.lycoris.loconautics.trainphysics.state.SableTrainRegistry;
import com.lycoris.loconautics.trainphysics.state.CartEvent;
import com.lycoris.loconautics.trainphysics.state.CartLifecycle;
import com.simibubi.create.content.trains.graph.TrackGraphLocation;
import com.simibubi.create.content.trains.track.ITrackBlock;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Clearable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public final class TrainStructures {
    public static final ResourceLocation DEFAULT_CART = LoconauticsConstants.id("default_cart");

    public static final int MAX_CARS = 32;
    public static final int MAX_CART_SIDE = 64;
    public static final int MAX_CART_VOLUME = 65536;

    private static final TagKey<Block> BOGEYS = TagKey.create(Registries.BLOCK, LoconauticsConstants.id("bogeys"));

    private TrainStructures() {
    }

    public static final ResourceLocation BOILER_CART = LoconauticsConstants.id("boiler_cart");

    @Nullable
    public static CompoundTag defaultCart(ServerLevel level) {
        return bundled(level, DEFAULT_CART);
    }

    @Nullable
    public static CompoundTag boilerCart(ServerLevel level) {
        return bundled(level, BOILER_CART);
    }

    @Nullable
    private static CompoundTag bundled(ServerLevel level, ResourceLocation id) {
        StructureTemplate template = level.getServer().getStructureManager().get(id).orElse(null);
        if (template == null) {
            LoconauticsConstants.LOGGER.warn("[sabletrain] no cart structure at {}", id);
            return null;
        }
        return template.save(new CompoundTag());
    }

    @Nullable
    public static CompoundTag capture(ServerLevel level, ServerSubLevel sub) {
        var box = sub.getPlot().getBoundingBox();
        BlockPos min = new BlockPos(box.minX(), box.minY(), box.minZ());
        Vec3i size = new Vec3i(box.maxX() - box.minX() + 1, box.maxY() - box.minY() + 1,
                box.maxZ() - box.minZ() + 1);
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(level, min, size, true, null);
        return template.save(new CompoundTag());
    }

    public static void removeBody(ServerLevel level, SableTrain train) {
        UUID subId = train.car().subLevelId();
        CartLifecycle.fire(train, CartEvent.REMOVED);
        SableTrainRegistry.remove(train.id());
        SableTrainPersistence.unpersist(level.getServer(), train.id());
        SableTrainSyncPacket.broadcastRemoval(subId);
        ServerSubLevel sub = SubLevelData.resolve(level, subId);
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (sub == null || container == null) {
            return;
        }
        wipePlot(level, sub);
        if (container.getSubLevel(subId) == sub) {
            container.removeSubLevel(sub, SubLevelRemovalReason.REMOVED);
        }
    }

    private static void wipePlot(ServerLevel level, ServerSubLevel sub) {
        var box = sub.getPlot().getBoundingBox();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int y = box.minY(); y <= box.maxY(); y++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    pos.set(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        Clearable.tryClear(level.getBlockEntity(pos));
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    public record Placement(boolean success, String failure, UUID trainId) {
        static Placement failed(String reason) {
            return new Placement(false, reason, null);
        }
    }

    // a curve has no block under it, so the cart goes where the rail point is
    public static Placement place(ServerLevel level, CompoundTag structureTag, TrackGraphLocation loc, Vec3 railPoint,
                                  Vec3 upNormal, Vec3 look, UUID owner, @Nullable String name) {
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), structureTag);

        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotationFor(look, cartFront(template)))
                .setIgnoreEntities(true);
        BlockPos anchor = bogeyAnchor(template, settings);
        if (anchor == null) {
            return Placement.failed("the stored cart has no bogey in it");
        }
        BlockPos seat = BlockPos.containing(railPoint);
        SableTrainSpawner.TrackHit rail = SableTrainSpawner.findRailBelow(level, seat, look);
        if (rail != null && seat.getY() <= rail.railY()) {
            seat = seat.above(rail.railY() + 1 - seat.getY());
        }
        BlockPos origin = seat.subtract(anchor);
        if (!roomToPlace(level, template, settings, origin)) {
            return Placement.failed("there is something in the way, clear the space above the track");
        }
        if (!template.placeInWorld(level, origin, origin, settings, level.getRandom(), Block.UPDATE_CLIENTS)) {
            return Placement.failed("the cart could not be placed here");
        }
        randomizeFrequencies(level, template, settings, origin);

        SableTrain train = SableTrainSpawner.assembleAt(level, seat, look, owner, name);
        if (train == null) {
            clearPlaced(level, template, settings, origin);
            return Placement.failed("the cart would not assemble, check it is on the rail");
        }
        // the assembled reference forward follows the rail edge, not the cart, so the nose picks which way the cart lies
        Vec3 carLook = SableTrainSpawner.facesAgainst(level, train, SableTrainDriver.axleNose(train))
                ? look.reverse() : look;
        SableTrainSpawner.seatCarAt(level, train, loc, upNormal, carLook, false, true);
        return new Placement(true, null, train.id());
    }

    public static final String TRAIN_IN_THE_WAY = "another train is on the track there";

    private record RailHead(TrackGraphLocation location, Vec3 upNormal) {
    }

    @Nullable
    private static RailHead railHeadAt(ServerLevel level, RailPick pick, Vec3 look) {
        BlockState trackState = level.getBlockState(pick.pos());
        if (!(trackState.getBlock() instanceof ITrackBlock track)) {
            return null;
        }
        TrackGraphLocation head = pick.graphLocation(level, track, trackState, look);
        if (head == null || head.graph == null) {
            return null;
        }
        return new RailHead(head, track.getUpNormal(level, pick.pos(), trackState));
    }

    // per cart, its center distance from the head and then its half length
    private static List<double[]> cartSpans(ServerLevel level, List<CompoundTag> structures) {
        List<double[]> spans = new ArrayList<>(structures.size());
        double cursor = 0.0;
        double prevHalf = 0.0;
        for (CompoundTag structure : structures) {
            double half = length(level, structure) / 2.0;
            cursor += spans.isEmpty() ? half : prevHalf + TrainLength.COUPLING_GAP + half;
            prevHalf = half;
            spans.add(new double[]{cursor, half});
        }
        return spans;
    }

    private static boolean anyCartBlocked(ServerLevel level, List<double[]> spans, RailHead head, Vec3 look) {
        for (double[] cart : spans) {
            PlacementClearance.Span span = PlacementClearance.between(
                    railPointBack(head, look, cart[0] - cart[1]), railPointBack(head, look, cart[0] + cart[1]));
            if (span != null && PlacementClearance.blocker(level, span, Set.of()) != null) {
                return true;
            }
        }
        return false;
    }

    public static boolean blockedByTrain(ServerLevel level, List<CompoundTag> structures, RailPick pick, Vec3 look) {
        RailHead head = railHeadAt(level, pick, look);
        return head != null && anyCartBlocked(level, cartSpans(level, structures), head, look);
    }

    private record CartSeat(TrackGraphLocation location, Vec3 rear, Vec3 center, Vec3 front) {
    }

    @Nullable
    private static Vec3 railPointBack(RailHead head, Vec3 look, double dist) {
        return railPoint(SableTrainSpawner.locationBack(head.location(), head.upNormal(), look, dist, true));
    }

    @Nullable
    private static List<CartSeat> seatsFor(List<double[]> spans, RailHead head, Vec3 look) {
        List<CartSeat> seats = new ArrayList<>(spans.size());
        for (double[] cart : spans) {
            TrackGraphLocation location = SableTrainSpawner.locationBack(head.location(), head.upNormal(), look,
                    cart[0], true);
            Vec3 center = railPoint(location);
            Vec3 rear = railPointBack(head, look, cart[0] - cart[1]);
            Vec3 front = railPointBack(head, look, cart[0] + cart[1]);
            if (center == null || rear == null || front == null) {
                return null;
            }
            seats.add(new CartSeat(location, rear, center, front));
        }
        return seats;
    }

    public static Placement placeAll(ServerPlayer player, List<CompoundTag> structures, RailPick pick, Vec3 look,
                                     @Nullable String name) {
        ServerLevel level = player.serverLevel();
        if (structures.isEmpty()) {
            return Placement.failed("nothing stored in that relocator");
        }
        String forged = refuseForged(structures);
        if (forged != null) {
            return Placement.failed(forged);
        }
        if (!(level.getBlockState(pick.pos()).getBlock() instanceof ITrackBlock)) {
            return Placement.failed("that is not a track block");
        }
        RailHead head = railHeadAt(level, pick, look);
        if (head == null) {
            return Placement.failed("no track graph here, is this rail connected to anything");
        }
        List<double[]> spans = cartSpans(level, structures);
        if (anyCartBlocked(level, spans, head, look)) {
            return Placement.failed(TRAIN_IN_THE_WAY);
        }
        List<CartSeat> seats = seatsFor(spans, head, look);
        if (seats == null) {
            return Placement.failed("not enough track to place the whole train");
        }
        for (CartSeat seat : seats) {
            for (Vec3 end : List.of(seat.rear(), seat.center(), seat.front())) {
                if (!level.mayInteract(player, BlockPos.containing(end))) {
                    return Placement.failed("you cannot build there");
                }
            }
        }

        List<UUID> placedIds = new ArrayList<>(seats.size());
        for (int i = 0; i < seats.size(); i++) {
            CartSeat seat = seats.get(i);
            Placement placed = place(level, structures.get(i), seat.location(), seat.center(), head.upNormal(), look,
                    player.getUUID(), name);
            if (!placed.success()) {
                removeBodies(level, placedIds);
                return placed;
            }
            placedIds.add(placed.trainId());
        }
        return new Placement(true, null, placedIds.get(0));
    }

    private static void removeBodies(ServerLevel level, List<UUID> trainIds) {
        for (UUID trainId : trainIds) {
            SableTrain train = SableTrainRegistry.get(trainId);
            if (train != null) {
                removeBody(level, train);
            }
        }
    }

    @Nullable
    public static String refuseForged(List<CompoundTag> structures) {
        if (structures.size() > MAX_CARS) {
            return "that stored train has too many carts";
        }
        for (CompoundTag structure : structures) {
            String refused = refuseForgedCart(structure);
            if (refused != null) {
                return refused;
            }
        }
        return null;
    }

    @Nullable
    private static String refuseForgedCart(CompoundTag structure) {
        ListTag size = structure.getList("size", Tag.TAG_INT);
        if (size.size() != 3 || structure.contains("palettes")) {
            return "that stored cart is not a valid structure";
        }
        int sizeX = size.getInt(0);
        int sizeY = size.getInt(1);
        int sizeZ = size.getInt(2);
        long volume = (long) sizeX * sizeY * sizeZ;
        boolean inside = Math.min(sizeX, Math.min(sizeY, sizeZ)) >= 1
                && Math.max(sizeX, Math.max(sizeY, sizeZ)) <= MAX_CART_SIDE;
        if (!inside || volume > MAX_CART_VOLUME) {
            return "that stored cart is too big";
        }
        ListTag palette = structure.getList("palette", Tag.TAG_COMPOUND);
        ListTag blocks = structure.getList("blocks", Tag.TAG_COMPOUND);
        if (palette.size() > volume || blocks.size() > volume) {
            return "that stored cart is too big";
        }
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            ListTag pos = block.getList("pos", Tag.TAG_INT);
            int state = block.getInt("state");
            boolean valid = pos.size() == 3 && pos.getInt(0) >= 0 && pos.getInt(0) < sizeX
                    && pos.getInt(1) >= 0 && pos.getInt(1) < sizeY && pos.getInt(2) >= 0 && pos.getInt(2) < sizeZ
                    && state >= 0 && state < palette.size();
            if (!valid) {
                return "that stored cart is not a valid structure";
            }
        }
        Set<String> checked = new HashSet<>();
        for (int i = 0; i < palette.size(); i++) {
            String blockName = palette.getCompound(i).getString("Name");
            ResourceLocation blockId = ResourceLocation.tryParse(blockName);
            if (checked.add(blockName) && blockId != null
                    && BuiltInRegistries.BLOCK.getOptional(blockId).filter(TrainStructures::onlyOpCanPlace).isPresent()) {
                return "that stored cart holds a block only operators may place";
            }
        }
        return null;
    }

    private static boolean onlyOpCanPlace(Block block) {
        if (block instanceof GameMasterBlock) {
            return true;
        }
        BlockState state = block.defaultBlockState();
        return block instanceof EntityBlock entityBlock && state.hasBlockEntity()
                && entityBlock.newBlockEntity(BlockPos.ZERO, state) instanceof BlockEntity entity
                && entity.onlyOpCanSetNbt();
    }

    @Nullable
    private static Vec3 railPoint(@Nullable TrackGraphLocation loc) {
        if (loc == null) {
            return null;
        }
        var point = RailFollower.pointAt(loc);
        return point == null ? null : point.getPosition(loc.graph);
    }

    public static double consistLength(ServerLevel level, List<CompoundTag> structures) {
        List<Double> lengths = new ArrayList<>();
        for (CompoundTag structure : structures) {
            lengths.add(length(level, structure));
        }
        return TrainLength.rake(lengths);
    }

    public static double length(ServerLevel level, CompoundTag structureTag) {
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), structureTag);
        Vec3i size = template.getSize();
        List<StructureTemplate.StructureBlockInfo> bogeys = bogeysIn(template, new StructurePlaceSettings());
        if (bogeys.isEmpty()) {
            return Math.max(size.getX(), size.getZ());
        }
        int minX = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (StructureTemplate.StructureBlockInfo info : bogeys) {
            minX = Math.min(minX, info.pos().getX());
            maxX = Math.max(maxX, info.pos().getX());
            minZ = Math.min(minZ, info.pos().getZ());
            maxZ = Math.max(maxZ, info.pos().getZ());
        }
        boolean alongX = maxX - minX != maxZ - minZ ? maxX - minX > maxZ - minZ : size.getX() >= size.getZ();
        double mid = alongX ? (minX + maxX) / 2.0 + 0.5 : (minZ + maxZ) / 2.0 + 0.5;
        int extent = alongX ? size.getX() : size.getZ();
        double spacing = Math.max(1.0, alongX ? maxX - minX : maxZ - minZ);
        return Math.max(spacing, 2.0 * Math.max(mid, extent - mid));
    }

    private static Rotation rotationFor(Vec3 look, Direction front) {
        Direction target = Direction.getNearest(look.x, 0.0, look.z);
        for (Rotation rotation : Rotation.values()) {
            if (rotation.rotate(front) == target) {
                return rotation;
            }
        }
        return Rotation.NONE;
    }

    // the bearing axle is the only block that knows which end of a cart is the front, everything else is symmetric
    private static Direction cartFront(StructureTemplate template) {
        List<StructureTemplate.StructureBlockInfo> axles = template.filterBlocks(BlockPos.ZERO,
                new StructurePlaceSettings(), LoconauticsRegistries.BEARING_AXLE.get());
        for (StructureTemplate.StructureBlockInfo info : axles) {
            Direction front = BearingAxleBlock.front(info.state());
            if (front.getAxis().isHorizontal()) {
                return front;
            }
        }
        return Direction.SOUTH;
    }

    private static List<StructureTemplate.StructureBlockInfo> bogeysIn(StructureTemplate template,
                                                                      StructurePlaceSettings settings) {
        List<StructureTemplate.StructureBlockInfo> found = new ArrayList<>();
        for (Holder<Block> bogey : BuiltInRegistries.BLOCK.getTagOrEmpty(BOGEYS)) {
            found.addAll(template.filterBlocks(BlockPos.ZERO, settings, bogey.value()));
        }
        return found;
    }

    @Nullable
    private static BlockPos bogeyAnchor(StructureTemplate template, StructurePlaceSettings settings) {
        List<StructureTemplate.StructureBlockInfo> found = bogeysIn(template, settings);
        BlockPos best = null;
        for (StructureTemplate.StructureBlockInfo info : found) {
            if (best == null || info.pos().getY() < best.getY()) {
                best = info.pos();
            }
        }
        return best;
    }

    public static void randomizeFrequencies(ServerLevel level, StructureTemplate template,
                                             StructurePlaceSettings settings, BlockPos origin) {
        ItemStack[] left = randomPair(level);
        ItemStack[] right = randomPair(level);
        ItemStack[] speed = randomPair(level);
        ItemStack[] direction = randomPair(level);

        forEachPlacedCell(template, settings, origin, pos -> {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof BearingAxleBlockEntity axle) {
                axle.setLeftFrequency(left[0], left[1]);
                axle.setRightFrequency(right[0], right[1]);
            } else if (be instanceof AnalogControllerBlockEntity controller) {
                controller.setFrequency(speed[0], speed[1]);
                controller.setBackwardFrequency(direction[0], direction[1]);
                controller.setLeftFrequency(left[0], left[1]);
                controller.setRightFrequency(right[0], right[1]);
            } else if (be instanceof TransmissionBlockEntity transmission) {
                transmission.setSpeedFrequency(speed[0], speed[1]);
                transmission.setDirectionFrequency(direction[0], direction[1]);
            }
            return true;
        });
    }

    private static boolean forEachPlacedCell(StructureTemplate template, StructurePlaceSettings settings,
                                             BlockPos origin, Predicate<BlockPos> visitor) {
        Vec3i size = template.getSize();
        BlockPos far = StructureTemplate.calculateRelativePosition(settings,
                new BlockPos(size.getX() - 1, size.getY() - 1, size.getZ() - 1));
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Math.min(0, far.getX()); x <= Math.max(0, far.getX()); x++) {
            for (int y = 0; y < size.getY(); y++) {
                for (int z = Math.min(0, far.getZ()); z <= Math.max(0, far.getZ()); z++) {
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (!visitor.test(pos)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static ItemStack[] randomPair(ServerLevel level) {
        return new ItemStack[]{randomFrequency(level), randomFrequency(level)};
    }

    private static ItemStack randomFrequency(ServerLevel level) {
        return BuiltInRegistries.ITEM.getRandom(level.getRandom())
                .map(holder -> new ItemStack(holder))
                .orElse(ItemStack.EMPTY);
    }

    private static void clearPlaced(ServerLevel level, StructureTemplate template, StructurePlaceSettings settings,
                                    BlockPos origin) {
        forEachPlacedCell(template, settings, origin, pos -> {
            if (!level.getBlockState(pos).isAir()) {
                Clearable.tryClear(level.getBlockEntity(pos));
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            return true;
        });
    }

    private static boolean roomToPlace(ServerLevel level, StructureTemplate template, StructurePlaceSettings settings,
                                       BlockPos origin) {
        return forEachPlacedCell(template, settings, origin, pos -> level.getBlockState(pos).canBeReplaced());
    }
}
