package com.lycoris.loconautics.client.light;

import net.minecraft.client.Minecraft;
import com.lycoris.loconautics.common.sable.SubLevelBlocks;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;
import it.unimi.dsi.fastutil.ints.IntArrayList;

final class BeamShadows {
    static final int SIZE = 64;
    private static final int HALF = SIZE / 2;
    private static final int AREA = SIZE * SIZE;
    private static final int VOLUME = AREA * SIZE;
    private static final int RECENTER = 8;
    private static final int SLICES_IDLE = 1;
    private static final int SLICES_BUILDING = 8;
    private static final long BODY_REFRESH_TICKS = 40L;
    private static final byte SOLID = (byte) 0xFF;
    static final int MAP_COLUMNS = 8;
    static final int MAP_ROWS = 4;
    private static final int MAX_BODIES = 16;
    private static final int DATA_WIDTH = 4;

    private static final Map<ClientSubLevel, Body> BODIES = new WeakHashMap<>();
    private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();

    private static ByteBuffer world;
    private static ByteBuffer spare;
    private static ByteBuffer grid;
    private static FloatBuffer data;
    private static final Body[] SLOTS = new Body[MAX_BODIES];
    private static int texture;
    private static int bodyTexture;
    private static int dataTexture;
    private static int bodyCount;
    private static int mapTexture;
    private static int mapFramebuffer;
    private static int mapRes;
    private static ClientLevel lastLevel;
    private static boolean placed;
    private static int originX;
    private static int originY;
    private static int originZ;
    private static int slice;
    private static int pending;

    private BeamShadows() {
    }

    static int texture() {
        if (texture == 0) {
            world = MemoryUtil.memCalloc(VOLUME);
            spare = MemoryUtil.memCalloc(VOLUME);
            grid = MemoryUtil.memCalloc(VOLUME);
            data = MemoryUtil.memCallocFloat(DATA_WIDTH * MAX_BODIES * 4);
            texture = volume(SIZE);
            bodyTexture = volume(SIZE * MAX_BODIES);
            dataTexture = GlStateManager._genTexture();
            GlStateManager._bindTexture(dataTexture);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            unpack();
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, DATA_WIDTH, MAX_BODIES, 0, GL11.GL_RGBA, GL11.GL_FLOAT, data);
        }
        return texture;
    }

    static int bodyTexture() {
        texture();
        return bodyTexture;
    }

    static int dataTexture() {
        texture();
        return dataTexture;
    }

    static int bodyCount() {
        return bodyCount;
    }

    private static int volume(int depth) {
        int id = GL11.glGenTextures();
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, id);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_S, GL13.GL_CLAMP_TO_BORDER);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL11.GL_TEXTURE_WRAP_T, GL13.GL_CLAMP_TO_BORDER);
        GL11.glTexParameteri(GL12.GL_TEXTURE_3D, GL12.GL_TEXTURE_WRAP_R, GL13.GL_CLAMP_TO_BORDER);
        unpack();
        GL12.glTexImage3D(GL12.GL_TEXTURE_3D, 0, GL30.GL_R8, SIZE, SIZE, depth, 0, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
        return id;
    }

    static int bindMap(int res) {
        if (mapTexture == 0) {
            mapTexture = GlStateManager._genTexture();
            mapFramebuffer = GlStateManager.glGenFramebuffers();
        }
        if (res != mapRes) {
            mapRes = res;
            GlStateManager._bindTexture(mapTexture);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            unpack();
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RG16F, res * MAP_COLUMNS, res * MAP_ROWS, 0, GL30.GL_RG, GL11.GL_FLOAT, null);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, mapFramebuffer);
            GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, mapTexture, 0);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, mapFramebuffer);
        GlStateManager._viewport(0, 0, res * MAP_COLUMNS, res * MAP_ROWS);
        return mapTexture;
    }

    static double originX() {
        return originX;
    }

    static double originY() {
        return originY;
    }

    static double originZ() {
        return originZ;
    }

    static void update(ClientLevel level, Vec3 camera, float partialTick) {
        texture();
        if (level != lastLevel) {
            lastLevel = level;
            placed = false;
            forgetBodies();
        }
        int cx = (int) Math.floor(camera.x) - HALF;
        int cy = (int) Math.floor(camera.y) - HALF;
        int cz = (int) Math.floor(camera.z) - HALF;
        if (!placed) {
            MemoryUtil.memSet(world, 0);
            originX = cx;
            originY = cy;
            originZ = cz;
            placed = true;
            pending = SIZE;
        } else if (Math.abs(cx - originX) >= RECENTER || Math.abs(cy - originY) >= RECENTER || Math.abs(cz - originZ) >= RECENTER) {
            shift(cx, cy, cz);
        }
        int slices = pending > 0 ? SLICES_BUILDING : SLICES_IDLE;
        for (int i = 0; i < slices; i++) {
            scan(level, slice);
            slice = (slice + 1) % SIZE;
            pending = Math.max(0, pending - 1);
        }
        upload(texture, 0, world);
        bodies(level, camera, partialTick);
    }

    static void clear() {
        lastLevel = null;
        placed = false;
        forgetBodies();
    }

    private static void forgetBodies() {
        BODIES.clear();
        Arrays.fill(SLOTS, null);
        bodyCount = 0;
    }

    private static void upload(int id, int z, ByteBuffer cells) {
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, id);
        unpack();
        GL12.glTexSubImage3D(GL12.GL_TEXTURE_3D, 0, 0, 0, z, SIZE, SIZE, SIZE, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, cells);
        GL11.glBindTexture(GL12.GL_TEXTURE_3D, 0);
    }

    private static void unpack() {
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL12.GL_UNPACK_SKIP_IMAGES, 0);
        GlStateManager._pixelStore(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 1);
    }

    private static void shift(int nx, int ny, int nz) {
        MemoryUtil.memSet(spare, 0);
        int dx = nx - originX;
        int dy = ny - originY;
        int dz = nz - originZ;
        int x0 = Math.max(0, -dx);
        int x1 = Math.min(SIZE, SIZE - dx);
        if (x1 > x0) {
            for (int z = 0; z < SIZE; z++) {
                int oz = z + dz;
                if (oz < 0 || oz >= SIZE) {
                    continue;
                }
                for (int y = 0; y < SIZE; y++) {
                    int oy = y + dy;
                    if (oy < 0 || oy >= SIZE) {
                        continue;
                    }
                    spare.put(z * AREA + y * SIZE + x0, world, oz * AREA + oy * SIZE + x0 + dx, x1 - x0);
                }
            }
        }
        ByteBuffer swap = world;
        world = spare;
        spare = swap;
        originX = nx;
        originY = ny;
        originZ = nz;
        pending = SIZE;
    }

    private static void scan(ClientLevel level, int x) {
        for (int z = 0; z < SIZE; z++) {
            for (int y = 0; y < SIZE; y++) {
                CURSOR.set(originX + x, originY + y, originZ + z);
                world.put(z * AREA + y * SIZE + x,
                        ShadowCasters.casts(level, CURSOR, level.getBlockState(CURSOR)) ? SOLID : 0);
            }
        }
    }

    private static void bodies(ClientLevel level, Vec3 camera, float partialTick) {
        bodyCount = 0;
        ClientSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        List<ClientSubLevel> near = new ArrayList<>();
        for (ClientSubLevel sub : container.getAllSubLevels()) {
            if (sub == null || sub.isRemoved()) {
                continue;
            }
            if (sub.boundingBox().maxX() < originX || sub.boundingBox().minX() > originX + SIZE
                    || sub.boundingBox().maxY() < originY || sub.boundingBox().minY() > originY + SIZE
                    || sub.boundingBox().maxZ() < originZ || sub.boundingBox().minZ() > originZ + SIZE) {
                continue;
            }
            near.add(sub);
        }
        near.sort(Comparator.comparingDouble(sub -> distanceSqr(sub, camera)));
        long tick = level.getGameTime();
        int count = Math.min(near.size(), MAX_BODIES);
        for (int slot = 0; slot < count; slot++) {
            ClientSubLevel sub = near.get(slot);
            Pose3dc pose = sub.renderPose(partialTick);
            Vector3d eye = pose.transformPositionInverse(new Vector3d(camera.x, camera.y, camera.z));
            var bounds = sub.getPlot().getBoundingBox();
            int x = window(eye.x, bounds.minX(), bounds.maxX());
            int y = window(eye.y, bounds.minY(), bounds.maxY());
            int z = window(eye.z, bounds.minZ(), bounds.maxZ());
            Body body = BODIES.get(sub);
            if (body == null || tick - body.tick >= BODY_REFRESH_TICKS || tick < body.tick
                    || body.x != x || body.y != y || body.z != z) {
                body = Body.of(sub, tick, x, y, z);
                BODIES.put(sub, body);
            }
            if (SLOTS[slot] != body) {
                SLOTS[slot] = body;
                body.fill(grid);
                upload(bodyTexture, slot * SIZE, grid);
            }
            Vector3d ax = axis(pose, camera, 1, 0, 0, eye);
            Vector3d ay = axis(pose, camera, 0, 1, 0, eye);
            Vector3d az = axis(pose, camera, 0, 0, 1, eye);
            int at = slot * DATA_WIDTH * 4;
            put(at, ax.x, ay.x, az.x, eye.x - x);
            put(at + 4, ax.y, ay.y, az.y, eye.y - y);
            put(at + 8, ax.z, ay.z, az.z, eye.z - z);
            put(at + 12, width(x, bounds.maxX()), width(y, bounds.maxY()), width(z, bounds.maxZ()), 0.0);
        }
        bodyCount = count;
        if (count > 0) {
            GlStateManager._bindTexture(dataTexture);
            unpack();
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, DATA_WIDTH, MAX_BODIES, GL11.GL_RGBA, GL11.GL_FLOAT, data);
        }
    }

    private static double distanceSqr(ClientSubLevel sub, Vec3 camera) {
        var box = sub.boundingBox();
        double x = Math.max(0.0, Math.max(box.minX() - camera.x, camera.x - box.maxX()));
        double y = Math.max(0.0, Math.max(box.minY() - camera.y, camera.y - box.maxY()));
        double z = Math.max(0.0, Math.max(box.minZ() - camera.z, camera.z - box.maxZ()));
        return x * x + y * y + z * z;
    }

    private static int window(double eye, int min, int max) {
        if (max - min < SIZE) {
            return min;
        }
        int start = Math.floorDiv((int) Math.floor(eye) - HALF, RECENTER) * RECENTER;
        return Math.max(min, Math.min(start, max - SIZE + 1));
    }

    private static int width(int start, int max) {
        return Math.min(SIZE, max - start + 1);
    }

    private static Vector3d axis(Pose3dc pose, Vec3 camera, int x, int y, int z, Vector3d eye) {
        return pose.transformPositionInverse(new Vector3d(camera.x + x, camera.y + y, camera.z + z)).sub(eye);
    }

    private static void put(int at, double a, double b, double c, double d) {
        data.put(at, (float) a).put(at + 1, (float) b).put(at + 2, (float) c).put(at + 3, (float) d);
    }

    private static final class Body {
        private final long tick;
        private final int x;
        private final int y;
        private final int z;
        private final IntArrayList cells;

        private Body(long tick, int x, int y, int z, IntArrayList cells) {
            this.tick = tick;
            this.x = x;
            this.y = y;
            this.z = z;
            this.cells = cells;
        }

        static Body of(ClientSubLevel sub, long tick, int x, int y, int z) {
            IntArrayList found = new IntArrayList();
            ClientLevel level = Minecraft.getInstance().level;
            SubLevelBlocks.forEachBlock(sub, (localPos, state) -> {
                int cx = localPos.getX() - x;
                int cy = localPos.getY() - y;
                int cz = localPos.getZ() - z;
                if (cx >= 0 && cy >= 0 && cz >= 0 && cx < SIZE && cy < SIZE && cz < SIZE
                        && ShadowCasters.casts(level, localPos, state)) {
                    found.add(cz * AREA + cy * SIZE + cx);
                }
                return true;
            });
            return new Body(tick, x, y, z, found);
        }

        void fill(ByteBuffer target) {
            MemoryUtil.memSet(target, 0);
            for (int i = 0; i < cells.size(); i++) {
                target.put(cells.getInt(i), SOLID);
            }
        }
    }
}
