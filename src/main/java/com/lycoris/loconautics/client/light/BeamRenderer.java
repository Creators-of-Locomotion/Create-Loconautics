package com.lycoris.loconautics.client.light;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.config.LoconauticsConfig;
import com.lycoris.loconautics.config.LoconauticsConfig.BeamQuality;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import foundry.veil.Veil;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.VeilRenderer;
import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.api.client.render.light.data.AreaLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import foundry.veil.api.client.render.rendertype.VeilRenderType;
import foundry.veil.api.client.render.shader.program.ShaderProgram;
import foundry.veil.api.client.render.vertex.VertexArray;
import foundry.veil.api.client.render.vertex.VertexArrayBuilder;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;

public final class BeamRenderer {
    public static final float MIN_RANGE = 0.5F;
    public static final float MAX_RANGE = 64.0F;
    public static final float MIN_ANGLE = (float) Math.toRadians(1.0);
    public static final float MAX_ANGLE = (float) Math.toRadians(60.0);
    public static final float MAX_NEAR_RADIUS = 2.0F;
    public static final float MAX_INTENSITY = 4.0F;
    public static final float MAX_DENSITY = 4.0F;
    public static final float MIN_FALLOFF = 0.2F;
    public static final float MAX_FALLOFF = 4.0F;
    public static final int MAX_BEAMS = 32;
    public static final double FADE_BAND = 16.0;
    public static final double APEX_OFFSET = 0.05;

    private static final boolean DEBUG = !FMLEnvironment.production;
    private static final int DEBUG_EVERY = 600;
    private static final int QUERIES = 3;
    private static final float DAY_STRENGTH = 0.06F;
    private static final float LIGHT_GAIN = 1.0F;
    private static final float LIGHT_REACH = 1.25F;
    private static final float LIGHT_SPREAD = 1.15F;
    private static final float LIGHT_MIN = 0.02F;
    private static final float LIGHT_MIN_SIZE = 0.05F;
    private static final float SURFACE_WITH_LIGHT = 0.35F;
    private static final float START_SOFT = 0.2F;
    private static final float END_SOFT = 0.2F;
    private static final float SURFACE_REF = 6.0F;
    private static final float PARTICLE_GAIN = 1.5F;
    private static final int FULL_BEAMS = 12;
    private static final int FULL_INSIDE = 4;
    private static final double LOD_DISTANCE = 48.0;
    private static final double INSIDE_MARGIN = 0.5;
    private static final int SEGMENTS = 16;
    private static final float INFLATE = (float) (1.02 / Math.cos(Math.PI / SEGMENTS));
    private static final int STRIDE = 80;
    private static final int FLAT_QUADS = 4;
    private static final int PART_VOLUME = 1;
    private static final int PART_SURFACE = 2;
    private static final int PART_LENS = 4;
    private static final int SHADOW_WRAP = 1024;
    private static final long TIME_WRAP = 72000L;
    private static final int MAP_HIGH = 64;
    private static final int MAP_MEDIUM = 32;
    private static final int MAP_LOW = 16;
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(LoconauticsConstants.MOD_ID, "beam");
    private static final ResourceLocation BUFFERS = ResourceLocation.fromNamespaceAndPath(LoconauticsConstants.MOD_ID, "beam_lights");
    private static final int LIGHT_BUFFERS = DynamicBufferType.encode(DynamicBufferType.ALBEDO, DynamicBufferType.NORMAL);

    private static final Map<Object, BeamParams> BEAMS = new ConcurrentHashMap<>();
    private static final Set<BeamSource> SOURCES = ConcurrentHashMap.newKeySet();
    private static final Map<Object, BeamLight> LIGHTS = new HashMap<>();
    private static final Beam[] DRAWN = new Beam[MAX_BEAMS];
    private static final Beam[] ORDER = new Beam[MAX_BEAMS];
    private static final int[] ORDER_STEPS = new int[MAX_BEAMS];
    private static final GlState STATE = new GlState();
    private static final int[] GPU_QUERIES = new int[QUERIES];
    private static final boolean[] GPU_PENDING = new boolean[QUERIES];

    private static boolean enabled = true;
    private static int maxBeams = 16;
    private static BeamQuality quality = BeamQuality.MEDIUM;
    private static boolean groundLights = true;
    private static boolean shadows;
    private static double maxDistance = 96.0;
    private static boolean glare = true;
    private static float glareSize = 1.0F;
    private static float beamNoise = 0.5F;

    private static VertexArray mesh;
    private static int instanceBuffer;
    private static VertexArray flatMesh;
    private static int flatBuffer;
    private static TextureTarget fullCopy;
    private static TextureTarget lowCopy;
    private static TextureTarget lowTarget;
    private static boolean buffersOn;
    private static int drawnCount;
    private static float drawnStrength;
    private static float fogStart = Float.MAX_VALUE;
    private static float fogEnd;
    private static long cpuSubmit;
    private static long cpuFrame;
    private static long cpuMax;
    private static long timedFrames;
    private static int gpuSlot;
    private static long gpuSamples;
    private static long gpuTotal;
    private static long gpuMax;
    private static boolean gpuOpen;

    private BeamRenderer() {
    }

    public static void submit(Object key, BeamParams params) {
        if (key != null && params != null) {
            BEAMS.put(key, params);
        }
    }

    public static void register(BeamSource source) {
        if (source != null) {
            SOURCES.add(source);
        }
    }

    public static void unregister(BeamSource source) {
        SOURCES.remove(source);
    }

    public static void clear() {
        BEAMS.clear();
        if (RenderSystem.isOnRenderThread()) {
            freeLights();
        } else {
            RenderSystem.recordRenderCall(BeamRenderer::freeLights);
        }
    }

    public static void lightAt(double x, double y, double z, float[] out) {
        out[0] = 0.0F;
        out[1] = 0.0F;
        out[2] = 0.0F;
        for (int i = 0; i < drawnCount; i++) {
            DRAWN[i].light(x, y, z, drawnStrength, out);
        }
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            fogStart = RenderSystem.getShaderFogStart();
            fogEnd = RenderSystem.getShaderFogEnd();
            return;
        }
        if (stage != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        readConfig();
        if (!enabled) {
            BEAMS.clear();
            drawnCount = 0;
            if (!LIGHTS.isEmpty() || buffersOn) {
                freeLights();
            }
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        long t0 = DEBUG ? System.nanoTime() : 0L;
        for (BeamSource source : SOURCES) {
            source.submit(partialTick, camera);
        }
        long t1 = DEBUG ? System.nanoTime() : 0L;
        if (!BEAMS.isEmpty() || !LIGHTS.isEmpty() || drawnCount > 0) {
            frame(camera, event.getFrustum(), partialTick);
        }
        if (DEBUG) {
            time(t0, t1);
        }
    }

    private static void readConfig() {
        if (!LoconauticsConfig.CLIENT_SPEC.isLoaded()) {
            return;
        }
        enabled = LoconauticsConfig.HEADLIGHT_BEAMS.get();
        maxBeams = Mth.clamp(LoconauticsConfig.HEADLIGHT_MAX_BEAMS.get(), 1, MAX_BEAMS);
        quality = LoconauticsConfig.HEADLIGHT_QUALITY.get();
        groundLights = LoconauticsConfig.HEADLIGHT_GROUND_LIGHTS.get();
        shadows = LoconauticsConfig.HEADLIGHT_SHADOWS.get();
        maxDistance = LoconauticsConfig.HEADLIGHT_MAX_DISTANCE.get();
        glare = LoconauticsConfig.HEADLIGHT_GLARE.get();
        glareSize = (float) Mth.clamp(LoconauticsConfig.HEADLIGHT_GLARE_SIZE.get(), 0.0, 2.0);
        beamNoise = (float) Mth.clamp(LoconauticsConfig.HEADLIGHT_BEAM_NOISE.get(), 0.0, 1.0);
    }

    private static void time(long t0, long t1) {
        long t2 = System.nanoTime();
        cpuSubmit += t1 - t0;
        cpuFrame += t2 - t1;
        cpuMax = Math.max(cpuMax, t2 - t0);
        if (++timedFrames < DEBUG_EVERY) {
            return;
        }
        LoconauticsConstants.LOGGER.info("Beam timing over {} frames: submit {} us avg, frame {} us avg, worst {} us, gpu {} us avg over {} samples, gpu worst {} us, {} drawn, quality {}, shadows {}, glare {}",
                timedFrames, cpuSubmit / timedFrames / 1000, cpuFrame / timedFrames / 1000, cpuMax / 1000,
                gpuSamples == 0 ? 0 : gpuTotal / gpuSamples / 1000, gpuSamples, gpuMax / 1000, drawnCount, quality, shadows, glare);
        timedFrames = 0;
        cpuSubmit = 0;
        cpuFrame = 0;
        cpuMax = 0;
        gpuSamples = 0;
        gpuTotal = 0;
        gpuMax = 0;
    }

    private static float daylight(Vec3 camera, float partialTick) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimensionType().hasSkyLight()) {
            return 0.0F;
        }
        float sun = Mth.clamp((level.getSkyDarken(partialTick) - 0.2F) / 0.8F, 0.0F, 1.0F);
        float open = level.getBrightness(LightLayer.SKY, BlockPos.containing(camera)) / 15.0F;
        float day = sun * open;
        return day * day * (3.0F - 2.0F * day);
    }

    private static void frame(Vec3 camera, Frustum frustum, float partialTick) {
        List<Map.Entry<Object, BeamParams>> drained = new ArrayList<>(BEAMS.entrySet());
        for (Map.Entry<Object, BeamParams> entry : drained) {
            BEAMS.remove(entry.getKey(), entry.getValue());
        }
        float day = daylight(camera, partialTick);
        float strength = Mth.lerp(day, 1.0F, DAY_STRENGTH);
        List<Map.Entry<Object, Beam>> valid = new ArrayList<>(drained.size());
        for (Map.Entry<Object, BeamParams> entry : drained) {
            Beam beam = Beam.of(entry.getValue(), camera, entry.getKey());
            if (beam != null) {
                valid.add(Map.entry(entry.getKey(), beam));
            }
        }
        valid.sort((a, b) -> Double.compare(a.getValue().dist(), b.getValue().dist()));
        int kept = Math.min(valid.size(), maxBeams);
        boolean veilLights = groundLights && !Veil.IRIS;
        Set<Object> lit = new HashSet<>();
        List<Beam> visible = new ArrayList<>(kept);
        for (int i = 0; i < kept; i++) {
            Map.Entry<Object, Beam> entry = valid.get(i);
            Beam beam = entry.getValue();
            if (veilLights && updateLight(entry.getKey(), beam, 1.0F - day)) {
                lit.add(entry.getKey());
            }
            if (frustum.isVisible(beam.box())) {
                visible.add(beam);
            }
        }
        LIGHTS.entrySet().removeIf(entry -> {
            if (lit.contains(entry.getKey())) {
                return false;
            }
            entry.getValue().handle().free();
            return true;
        });
        setBuffers(!LIGHTS.isEmpty());
        drawnCount = visible.size();
        drawnStrength = strength;
        for (int i = 0; i < MAX_BEAMS; i++) {
            DRAWN[i] = i < drawnCount ? visible.get(i) : null;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (shadows && drawnCount > 0 && level != null) {
            BeamShadows.update(level, camera, partialTick);
        } else if (!shadows) {
            BeamShadows.clear();
        }
        float time = level == null ? 0.0F : ((level.getGameTime() % TIME_WRAP) + partialTick) / 20.0F;
        draw(camera, lit, strength, time);
    }

    private static boolean updateLight(Object key, Beam beam, float night) {
        float brightness = beam.intensity() * LIGHT_GAIN * night;
        if (brightness < LIGHT_MIN) {
            return false;
        }
        BeamLight light = LIGHTS.get(key);
        if (light == null || !light.handle().isValid()) {
            AreaLightData data = new AreaLightData();
            data.setOcclusionEnabled(shadows);
            light = new BeamLight(VeilRenderSystem.renderer().getLightRenderer().addLight(data));
            LIGHTS.put(key, light);
        }
        light.apply(new LightState(beam.ox(), beam.oy(), beam.oz(), beam.dx(), beam.dy(), beam.dz(), Math.max(beam.near(), LIGHT_MIN_SIZE),
                Math.min(beam.angle() * LIGHT_SPREAD, Mth.HALF_PI), beam.range() * LIGHT_REACH, beam.rgb(), brightness, shadows));
        return true;
    }

    private static void setBuffers(boolean on) {
        if (on == buffersOn) {
            return;
        }
        buffersOn = on;
        VeilRenderer renderer = VeilRenderSystem.renderer();
        if (on) {
            renderer.enableBuffers(BUFFERS, DynamicBufferType.ALBEDO, DynamicBufferType.NORMAL);
        } else {
            renderer.disableBuffers(BUFFERS);
        }
    }

    private static void freeLights() {
        for (BeamLight light : LIGHTS.values()) {
            light.handle().free();
        }
        LIGHTS.clear();
        setBuffers(false);
    }

    private static void draw(Vec3 camera, Set<Object> lit, float strength, float time) {
        if (drawnCount == 0) {
            return;
        }
        ShaderProgram program = VeilRenderSystem.renderer().getShaderManager().getShader(ID);
        RenderType renderType = VeilRenderType.get(ID);
        if (program == null || renderType == null) {
            return;
        }
        gpuBegin();
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        int previous = GlStateManager._getInteger(GL30.GL_FRAMEBUFFER_BINDING);
        boolean high = quality == BeamQuality.HIGH;
        int scale = quality == BeamQuality.LOW ? 4 : 2;
        int width = Math.max(1, (main.width + scale - 1) / scale);
        int height = Math.max(1, (main.height + scale - 1) / scale);
        fullCopy = target(fullCopy, main, main.width, main.height, GL11.GL_NEAREST);
        lowCopy = target(lowCopy, main, width, height, GL11.GL_NEAREST);
        lowTarget = target(lowTarget, main, width, height, GL11.GL_NEAREST);
        blit(main.frameBufferId, main.width, main.height, fullCopy.frameBufferId, main.width, main.height,
                high ? GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT : GL11.GL_DEPTH_BUFFER_BIT);
        blit(main.frameBufferId, main.width, main.height, lowCopy.frameBufferId, width, height, GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        lowTarget.clear(Minecraft.ON_OSX);
        blit(lowCopy.frameBufferId, width, height, lowTarget.frameBufferId, width, height, GL11.GL_DEPTH_BUFFER_BIT);
        if (mesh == null) {
            buildMeshes();
        }
        int near = high ? 8 : quality == BeamQuality.MEDIUM ? 6 : 4;
        int far = high ? 5 : quality == BeamQuality.MEDIUM ? 4 : 3;
        int outside = 0;
        int inside = drawnCount;
        int insideNear = 0;
        for (int i = 0; i < drawnCount; i++) {
            Beam beam = DRAWN[i];
            boolean holds = beam.holds(camera);
            boolean full = holds ? insideNear++ < FULL_INSIDE : i < FULL_BEAMS && beam.dist() < LOD_DISTANCE;
            int slot = holds ? --inside : outside++;
            ORDER[slot] = beam;
            ORDER_STEPS[slot] = full ? near : far;
        }
        boolean lightsDrawn = !lit.isEmpty() && (VeilRenderSystem.renderer().getActiveBuffers() & LIGHT_BUFFERS) == LIGHT_BUFFERS;
        float surface = lightsDrawn ? SURFACE_WITH_LIGHT : 1.0F;
        boolean glareOn = glare && glareSize > 0.0F;
        int lowParts = PART_VOLUME | (high ? 0 : PART_SURFACE) | (glareOn ? 0 : PART_LENS);
        program.setTexture("DepthSampler", GL11.GL_TEXTURE_2D, lowCopy.getDepthTextureId());
        program.setTexture("SceneSampler", GL11.GL_TEXTURE_2D, lowCopy.getColorTextureId());
        program.setTexture("LowSampler", GL11.GL_TEXTURE_2D, lowCopy.getColorTextureId());
        program.setTexture("FullDepthSampler", GL11.GL_TEXTURE_2D, fullCopy.getDepthTextureId());
        program.setTexture("ShadowGrid", GL12.GL_TEXTURE_3D, BeamShadows.texture());
        program.setTexture("ShadowMap", GL11.GL_TEXTURE_2D, lowCopy.getColorTextureId());
        program.setTexture("BodyGrid", GL12.GL_TEXTURE_3D, BeamShadows.bodyTexture());
        program.setTexture("BodyData", GL11.GL_TEXTURE_2D, BeamShadows.dataTexture());
        program.getUniformSafe("BodyCount").setInt(BeamShadows.bodyCount());
        program.getUniformSafe("ShadowOrigin").setVector((float) (BeamShadows.originX() - camera.x),
                (float) (BeamShadows.originY() - camera.y), (float) (BeamShadows.originZ() - camera.z));
        program.getUniformSafe("ShadowCell").setVector((float) Math.floorMod((int) BeamShadows.originX(), SHADOW_WRAP),
                (float) Math.floorMod((int) BeamShadows.originY(), SHADOW_WRAP), (float) Math.floorMod((int) BeamShadows.originZ(), SHADOW_WRAP));
        program.getUniformSafe("BeamTime").setFloat(time);
        program.getUniformSafe("BeamNoise").setFloat(beamNoise);
        float savedFogStart = RenderSystem.getShaderFogStart();
        float savedFogEnd = RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        int map = shadows ? BeamShadows.bindMap(high ? MAP_HIGH : quality == BeamQuality.MEDIUM ? MAP_MEDIUM : MAP_LOW) : 0;
        mesh.bind();
        mesh.setup(renderType);
        STATE.capture();
        if (shadows) {
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            flatMesh.bind();
            uploadMap(camera, strength);
            flatMesh.drawInstanced(drawnCount);
            program.setTexture("ShadowMap", GL11.GL_TEXTURE_2D, map);
            program.bindSamplers(0);
            mesh.bind();
        }
        lowTarget.bindWrite(true);
        GL11.glEnable(GL11.GL_BLEND);
        GL20.glBlendEquationSeparate(GL14.GL_FUNC_ADD, GL14.GL_FUNC_ADD);
        GL14.glBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ZERO, GL11.GL_ONE);
        GL11.glDepthMask(false);
        drawBeams(camera, outside, strength, surface, lowParts);
        main.bindWrite(true);
        program.setTexture("LowSampler", GL11.GL_TEXTURE_2D, lowTarget.getColorTextureId());
        program.bindSamplers(0);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        flatMesh.bind();
        uploadComposite();
        flatMesh.drawInstanced(1);
        if (high) {
            program.setTexture("DepthSampler", GL11.GL_TEXTURE_2D, fullCopy.getDepthTextureId());
            program.setTexture("SceneSampler", GL11.GL_TEXTURE_2D, fullCopy.getColorTextureId());
            program.bindSamplers(0);
            mesh.bind();
            drawBeams(camera, outside, strength, surface, PART_SURFACE);
        }
        if (glareOn) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            flatMesh.bind();
            uploadGlare(camera, strength);
            flatMesh.drawInstanced(drawnCount);
        }
        STATE.restore();
        mesh.clear(renderType);
        VertexArray.unbind();
        RenderSystem.setShaderFogStart(savedFogStart);
        RenderSystem.setShaderFogEnd(savedFogEnd);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);
        gpuEnd();
    }

    private static void drawBeams(Vec3 camera, int outside, float strength, float surface, int parts) {
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_CULL_FACE);
        if (outside > 0) {
            upload(camera, 0, outside, strength, surface, parts);
            GL11.glCullFace(GL11.GL_BACK);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            mesh.drawInstanced(outside);
        }
        if (outside < drawnCount) {
            upload(camera, outside, drawnCount, strength, surface, parts);
            GL11.glCullFace(GL11.GL_FRONT);
            GL11.glDepthFunc(GL11.GL_ALWAYS);
            mesh.drawInstanced(drawnCount - outside);
        }
    }

    private static void upload(Vec3 camera, int from, int to, float strength, float surface, int parts) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc((to - from) * STRIDE);
            for (int i = from; i < to; i++) {
                ORDER[i].write(data, camera, strength, surface, ORDER_STEPS[i], shadows ? i + 1 : 0, parts);
            }
            data.flip();
            VertexArray.upload(instanceBuffer, data, VertexArray.DrawUsage.DYNAMIC);
        }
    }

    private static void uploadMap(Vec3 camera, float strength) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc(drawnCount * STRIDE);
            for (int i = 0; i < drawnCount; i++) {
                ORDER[i].writeMap(data, camera, strength, i);
            }
            data.flip();
            VertexArray.upload(flatBuffer, data, VertexArray.DrawUsage.DYNAMIC);
        }
    }

    private static void uploadComposite() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.calloc(STRIDE);
            data.putFloat(STRIDE - 4, 1.0F);
            VertexArray.upload(flatBuffer, data, VertexArray.DrawUsage.DYNAMIC);
        }
    }

    private static void uploadGlare(Vec3 camera, float strength) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer data = stack.malloc(drawnCount * STRIDE);
            for (int i = 0; i < drawnCount; i++) {
                DRAWN[i].writeGlare(data, camera, strength, glareSize);
            }
            data.flip();
            VertexArray.upload(flatBuffer, data, VertexArray.DrawUsage.DYNAMIC);
        }
    }

    private static void blit(int from, int fromWidth, int fromHeight, int to, int toWidth, int toHeight, int mask) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to);
        GlStateManager._glBlitFrameBuffer(0, 0, fromWidth, fromHeight, 0, 0, toWidth, toHeight, mask, GL11.GL_NEAREST);
    }

    private static TextureTarget target(TextureTarget target, RenderTarget main, int width, int height, int filter) {
        if (target == null) {
            target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            target.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        } else if (target.width != width || target.height != height) {
            target.resize(width, height, Minecraft.ON_OSX);
        } else if (target.isStencilEnabled() == main.isStencilEnabled()) {
            return target;
        }
        if (main.isStencilEnabled() && !target.isStencilEnabled()) {
            target.enableStencil();
        }
        target.setFilterMode(filter);
        return target;
    }

    private static void gpuBegin() {
        if (!DEBUG || gpuOpen) {
            return;
        }
        if (GPU_QUERIES[0] == 0) {
            GL15.glGenQueries(GPU_QUERIES);
        }
        int query = GPU_QUERIES[gpuSlot];
        if (GPU_PENDING[gpuSlot] && GL15.glGetQueryObjecti(query, GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
            long ns = GL33.glGetQueryObjecti64(query, GL15.GL_QUERY_RESULT);
            gpuSamples++;
            gpuTotal += ns;
            gpuMax = Math.max(gpuMax, ns);
        }
        GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, query);
        gpuOpen = true;
    }

    private static void gpuEnd() {
        if (!gpuOpen) {
            return;
        }
        GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
        GPU_PENDING[gpuSlot] = true;
        gpuSlot = (gpuSlot + 1) % QUERIES;
        gpuOpen = false;
    }

    private static float clamp(float value, float min, float max) {
        return Float.isFinite(value) ? Mth.clamp(value, min, max) : min;
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static void buildMeshes() {
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(SEGMENTS * 12 * DefaultVertexFormat.POSITION.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
            for (int i = 0; i < SEGMENTS; i++) {
                double a0 = Math.PI * 2.0 * i / SEGMENTS;
                double a1 = Math.PI * 2.0 * (i + 1) / SEGMENTS;
                float x0 = (float) Math.cos(a0) * INFLATE;
                float y0 = (float) Math.sin(a0) * INFLATE;
                float x1 = (float) Math.cos(a1) * INFLATE;
                float y1 = (float) Math.sin(a1) * INFLATE;
                builder.addVertex(x0, y0, 0.0F);
                builder.addVertex(x1, y1, 0.0F);
                builder.addVertex(x1, y1, 1.0F);
                builder.addVertex(x0, y0, 0.0F);
                builder.addVertex(x1, y1, 1.0F);
                builder.addVertex(x0, y0, 1.0F);
                builder.addVertex(0.0F, 0.0F, 0.0F);
                builder.addVertex(x1, y1, 0.0F);
                builder.addVertex(x0, y0, 0.0F);
                builder.addVertex(0.0F, 0.0F, 1.0F);
                builder.addVertex(x0, y0, 1.0F);
                builder.addVertex(x1, y1, 1.0F);
            }
            mesh = VertexArray.create();
            mesh.upload(builder.buildOrThrow(), VertexArray.DrawUsage.STATIC);
        }
        instanceBuffer = instanceFormat(mesh);
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(FLAT_QUADS * 6 * DefaultVertexFormat.POSITION.getVertexSize())) {
            BufferBuilder builder = new BufferBuilder(bytes, VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
            for (int i = 0; i < FLAT_QUADS; i++) {
                float z = 2.0F + i;
                builder.addVertex(-1.0F, -1.0F, z);
                builder.addVertex(1.0F, -1.0F, z);
                builder.addVertex(1.0F, 1.0F, z);
                builder.addVertex(-1.0F, -1.0F, z);
                builder.addVertex(1.0F, 1.0F, z);
                builder.addVertex(-1.0F, 1.0F, z);
            }
            flatMesh = VertexArray.create();
            flatMesh.upload(builder.buildOrThrow(), VertexArray.DrawUsage.STATIC);
        }
        flatBuffer = instanceFormat(flatMesh);
    }

    private static int instanceFormat(VertexArray array) {
        int buffer = array.getOrCreateBuffer(VertexArray.INSTANCE_BUFFER);
        VertexArrayBuilder format = array.editFormat();
        format.defineVertexBuffer(VertexArray.INSTANCE_BUFFER, buffer, 0, STRIDE, 1);
        format.setVertexAttribute(1, VertexArray.INSTANCE_BUFFER, 4, VertexArrayBuilder.DataType.FLOAT, false, 0);
        format.setVertexAttribute(2, VertexArray.INSTANCE_BUFFER, 4, VertexArrayBuilder.DataType.FLOAT, false, 16);
        format.setVertexAttribute(3, VertexArray.INSTANCE_BUFFER, 4, VertexArrayBuilder.DataType.FLOAT, false, 32);
        format.setVertexAttribute(4, VertexArray.INSTANCE_BUFFER, 4, VertexArrayBuilder.DataType.FLOAT, false, 48);
        format.setVertexAttribute(5, VertexArray.INSTANCE_BUFFER, 4, VertexArrayBuilder.DataType.FLOAT, false, 64);
        return buffer;
    }

    private record Beam(double ox, double oy, double oz, float dx, float dy, float dz, float range, float angle, float tan, float near,
                        int rgb, float intensity, float density, float falloff, float fade, float seed, double dist) {
        static Beam of(BeamParams p, Vec3 camera, Object key) {
            double len = Math.sqrt((double) p.dx() * p.dx() + (double) p.dy() * p.dy() + (double) p.dz() * p.dz());
            if (!(len > 1.0E-6) || !Double.isFinite(len) || !Double.isFinite(p.ox() + p.oy() + p.oz())) {
                return null;
            }
            float intensity = clamp(p.intensity(), 0.0F, MAX_INTENSITY);
            float density = clamp(p.density(), 0.0F, MAX_DENSITY);
            if (intensity <= 0.0F || density <= 0.0F) {
                return null;
            }
            float range = clamp(p.range(), MIN_RANGE, MAX_RANGE);
            float angle = clamp(p.angleRad(), MIN_ANGLE, MAX_ANGLE);
            float tan = (float) Math.tan(angle);
            float near = clamp(p.nearRadius(), 0.0F, MAX_NEAR_RADIUS);
            double dx = p.dx() / len;
            double dy = p.dy() / len;
            double dz = p.dz() / len;
            double ox = p.ox() + dx * APEX_OFFSET;
            double oy = p.oy() + dy * APEX_OFFSET;
            double oz = p.oz() + dz * APEX_OFFSET;
            double dist = Math.sqrt(camera.distanceToSqr(ox, oy, oz));
            double limit = range + maxDistance;
            if (dist > limit) {
                return null;
            }
            float fade = (float) Mth.clamp((limit - dist) / FADE_BAND, 0.0, 1.0);
            return new Beam(ox, oy, oz, (float) dx, (float) dy, (float) dz, range, angle, tan, near, p.rgb(), intensity, density,
                    clamp(p.falloff(), MIN_FALLOFF, MAX_FALLOFF), fade, seed(key), dist);
        }

        private static float seed(Object key) {
            int h = key.hashCode() * 0x9E3779B9;
            return ((h >>> 16) & 0xFFFF) / 65536.0F * 0.98F;
        }

        AABB box() {
            float far = near + tan * range;
            double ex = Math.sqrt(Math.max(0.0, 1.0 - dx * dx)) * INFLATE;
            double ey = Math.sqrt(Math.max(0.0, 1.0 - dy * dy)) * INFLATE;
            double ez = Math.sqrt(Math.max(0.0, 1.0 - dz * dz)) * INFLATE;
            double fx = ox + dx * range;
            double fy = oy + dy * range;
            double fz = oz + dz * range;
            return new AABB(
                    Math.min(ox - ex * near, fx - ex * far), Math.min(oy - ey * near, fy - ey * far), Math.min(oz - ez * near, fz - ez * far),
                    Math.max(ox + ex * near, fx + ex * far), Math.max(oy + ey * near, fy + ey * far), Math.max(oz + ez * near, fz + ez * far));
        }

        boolean holds(Vec3 camera) {
            double qx = camera.x - ox;
            double qy = camera.y - oy;
            double qz = camera.z - oz;
            double s = qx * dx + qy * dy + qz * dz;
            if (s < -INSIDE_MARGIN || s > range + INSIDE_MARGIN) {
                return false;
            }
            double radius = (near + tan * Mth.clamp(s, 0.0, range)) * INFLATE + INSIDE_MARGIN;
            double px = qx - dx * s;
            double py = qy - dy * s;
            double pz = qz - dz * s;
            return px * px + py * py + pz * pz < radius * radius;
        }

        void light(double x, double y, double z, float strength, float[] out) {
            double qx = x - ox;
            double qy = y - oy;
            double qz = z - oz;
            double s = qx * dx + qy * dy + qz * dz;
            if (s <= 0.0 || s >= range) {
                return;
            }
            double px = qx - dx * s;
            double py = qy - dy * s;
            double pz = qz - dz * s;
            double radius = near + tan * s;
            double edge = (px * px + py * py + pz * pz) / (radius * radius);
            if (!(edge < 1.0)) {
                return;
            }
            float xr = (float) Math.sqrt(edge);
            float sf = (float) s;
            float f = sf / range;
            float start = Math.min(START_SOFT + 0.5F * near, 0.3F * range);
            float axial = (float) Math.pow(1.0F - f, falloff) * (1.0F - smooth(1.0F - END_SOFT, 1.0F, f)) * smooth(0.0F, start, sf);
            float profile = (1.0F - smooth(0.3F, 1.0F, xr)) * (0.75F + 0.25F * (1.0F - xr));
            float lit = 1.0F - (float) Math.exp(-PARTICLE_GAIN * intensity * profile * axial / (1.0F + sf / SURFACE_REF));
            float amount = lit * strength * fade / 255.0F;
            out[0] = 1.0F - (1.0F - out[0]) * (1.0F - ((rgb >> 16) & 0xFF) * amount);
            out[1] = 1.0F - (1.0F - out[1]) * (1.0F - ((rgb >> 8) & 0xFF) * amount);
            out[2] = 1.0F - (1.0F - out[2]) * (1.0F - (rgb & 0xFF) * amount);
        }

        void write(ByteBuffer data, Vec3 camera, float strength, float surface, int steps, int tile, int parts) {
            head(data, camera, fade / 255.0F, strength);
            data.putFloat(surface).putFloat(steps).putFloat(tile).putFloat(parts + seed);
        }

        void writeMap(ByteBuffer data, Vec3 camera, float strength, int tile) {
            head(data, camera, fade / 255.0F, strength);
            data.putFloat(tile % BeamShadows.MAP_COLUMNS).putFloat(tile / BeamShadows.MAP_COLUMNS).putFloat(0.0F).putFloat(2.0F);
        }

        void writeGlare(ByteBuffer data, Vec3 camera, float strength, float size) {
            head(data, camera, 1.0F / 255.0F, strength);
            data.putFloat(size).putFloat(fade).putFloat(seed).putFloat(0.0F);
        }

        private void head(ByteBuffer data, Vec3 camera, float color, float strength) {
            data.putFloat((float) (ox - camera.x)).putFloat((float) (oy - camera.y)).putFloat((float) (oz - camera.z)).putFloat(range);
            data.putFloat(dx).putFloat(dy).putFloat(dz).putFloat(near);
            data.putFloat(((rgb >> 16) & 0xFF) * color).putFloat(((rgb >> 8) & 0xFF) * color).putFloat((rgb & 0xFF) * color).putFloat(tan);
            data.putFloat(density).putFloat(falloff).putFloat(intensity).putFloat(strength);
        }
    }

    private record LightState(double x, double y, double z, float dx, float dy, float dz, float size, float angle, float distance,
                              int rgb, float brightness, boolean shadows) {
    }

    private static final class BeamLight {
        private final LightRenderHandle<AreaLightData> handle;
        private LightState state;

        BeamLight(LightRenderHandle<AreaLightData> handle) {
            this.handle = handle;
        }

        LightRenderHandle<AreaLightData> handle() {
            return handle;
        }

        void apply(LightState next) {
            if (next.equals(state)) {
                return;
            }
            state = next;
            AreaLightData data = handle.getLightData();
            boolean up = Math.abs(next.dy()) < 0.99F;
            data.getPositionMutable().set(next.x(), next.y(), next.z());
            data.getOrientationMutable().identity().lookAlong(-next.dx(), -next.dy(), -next.dz(), up ? 0.0F : 1.0F, up ? 1.0F : 0.0F, 0.0F);
            data.setSize(next.size(), next.size());
            data.setAngle(next.angle());
            data.setDistance(next.distance());
            data.setColor(((next.rgb() >> 16) & 0xFF) / 255.0F, ((next.rgb() >> 8) & 0xFF) / 255.0F, (next.rgb() & 0xFF) / 255.0F);
            data.setBrightness(next.brightness());
            data.setOcclusionEnabled(next.shadows());
        }
    }

    private static final class GlState {
        private boolean blend;
        private int srcRgb;
        private int dstRgb;
        private int srcAlpha;
        private int dstAlpha;
        private int equationRgb;
        private int equationAlpha;
        private boolean depthWrite;
        private boolean depthTest;
        private int depthFunc;
        private boolean cull;
        private int cullFace;

        void capture() {
            blend = GL11.glIsEnabled(GL11.GL_BLEND);
            srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
            dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
            srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
            dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
            equationRgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
            equationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
            depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
            depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
            cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            cullFace = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
        }

        void restore() {
            toggle(GL11.GL_BLEND, blend);
            GL20.glBlendEquationSeparate(equationRgb, equationAlpha);
            GL14.glBlendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            GL11.glDepthMask(depthWrite);
            toggle(GL11.GL_DEPTH_TEST, depthTest);
            GL11.glDepthFunc(depthFunc);
            toggle(GL11.GL_CULL_FACE, cull);
            GL11.glCullFace(cullFace);
        }

        private static void toggle(int cap, boolean on) {
            if (on) {
                GL11.glEnable(cap);
            } else {
                GL11.glDisable(cap);
            }
        }
    }
}
