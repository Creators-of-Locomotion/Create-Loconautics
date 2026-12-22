package com.lycoris.loconautics.client.copycat;

import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.copycatlight.CopycatLightBlockEntity;
import com.lycoris.loconautics.content.copycatlight.LightCube;
import com.lycoris.loconautics.content.copycatlight.Octant;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.palettes.ConnectedPillarBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import com.simibubi.create.content.decoration.copycat.FilteredBlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CopycatLightModel implements IDynamicBakedModel {
    private static final ResourceLocation LENS = LoconauticsConstants.id("block/headlight/lens/small");
    private static final float LENS_OFFSET = 0.02f;
    private static final AABB PREVIEW = new AABB(0.25, 0.25, 0.25, 0.75, 0.75, 0.75);
    private static final FaceBakery BAKERY = new FaceBakery();
    private static final ModelProperty<Map<Octant, ModelData[]>> DONOR_DATA = new ModelProperty<>();

    private final TextureAtlasSprite particle;
    private final ItemTransforms transforms;

    public CopycatLightModel(TextureAtlasSprite particle, ItemTransforms transforms) {
        this.particle = particle;
        this.transforms = transforms;
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction face,
                                             @NotNull RandomSource rand, @NotNull ModelData data,
                                             @Nullable RenderType renderType) {
        if (face != null) return Collections.emptyList();
        Map<Octant, LightCube> cubes = data.get(CopycatLightBlockEntity.CUBES);
        int lit = data.has(CopycatLightBlockEntity.LIT) ? data.get(CopycatLightBlockEntity.LIT) : 0;
        if (cubes == null) return preview(rand, renderType);
        Map<Octant, ModelData[]> donors = data.get(DONOR_DATA);
        List<BakedQuad> quads = new ArrayList<>();
        Map<Octant, LightCube> finalCubes = cubes;
        cubes.forEach((octant, cube) -> {
            ModelData[] faceData = donors == null ? null : donors.get(octant);
            if (donorDraws(cube, rand, renderType, faceData == null ? ModelData.EMPTY : faceData[0])) {
                List<BakedQuad> own = new ArrayList<>();
                if (faceData == null) {
                    CopycatQuads.crop(own, donor(cube), rand, renderType, octant.box(), octant.box(), ModelData.EMPTY);
                } else {
                    for (Direction side : Direction.values()) {
                        CopycatQuads.cropFace(own, donor(cube), rand, renderType, octant.box(), octant.box(),
                                faceData[side.ordinal()], side);
                    }
                }
                own.forEach(quad -> quads.add(retint(quad, octant)));
            }
            Octant ahead = octant.next(cube.facing());
            boolean covered = ahead != null && finalCubes.containsKey(ahead);
            if (!cube.plain() && !covered && (renderType == null || renderType == RenderType.cutout())) quads.add(lens(octant, cube.facing(), (lit >> octant.ordinal() & 1) != 0));
        });
        return quads;
    }

    private static BakedQuad retint(BakedQuad quad, Octant octant) {
        if (quad.getTintIndex() < 0) return quad;
        return new BakedQuad(quad.getVertices(), CopycatLightTint.DONOR_TINT * (octant.ordinal() + 1) + quad.getTintIndex(),
                quad.getDirection(), quad.getSprite(), quad.isShade());
    }

    private static BlockState donor(LightCube cube) {
        return cube.hasMaterial() ? cube.material() : AllBlocks.COPYCAT_BASE.getDefaultState();
    }

    private static boolean donorDraws(LightCube cube, RandomSource rand, @Nullable RenderType renderType,
                                      ModelData donorData) {
        BlockState material = donor(cube);
        return renderType == null
                || CopycatQuads.donorModel(material).getRenderTypes(material, rand, donorData).contains(renderType);
    }

    private List<BakedQuad> preview(RandomSource rand, @Nullable RenderType renderType) {
        List<BakedQuad> quads = new ArrayList<>();
        BlockState base = AllBlocks.COPYCAT_BASE.getDefaultState();
        if (renderType == null || CopycatQuads.donorModel(base).getRenderTypes(base, rand, ModelData.EMPTY).contains(renderType)) {
            CopycatQuads.crop(quads, base, rand, renderType, PREVIEW, PREVIEW, ModelData.EMPTY);
        }
        if (renderType == null || renderType == RenderType.cutout()) quads.add(lens(PREVIEW, CopycatLightTint.LENS_TINT, Direction.NORTH, false));
        return quads;
    }

    private static BakedQuad lens(Octant octant, Direction facing, boolean lit) {
        return lens(octant.box(), CopycatLightTint.LENS_TINT + octant.ordinal(), facing, lit);
    }

    private static BakedQuad lens(AABB box, int tint, Direction facing, boolean lit) {
        Vector3f from = new Vector3f((float) box.minX * 16, (float) box.minY * 16, (float) box.minZ * 16);
        Vector3f to = new Vector3f((float) box.maxX * 16, (float) box.maxY * 16, (float) box.maxZ * 16);
        float plane = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE
                ? (float) facing.getAxis().choose(to.x, to.y, to.z) + LENS_OFFSET
                : (float) facing.getAxis().choose(from.x, from.y, from.z) - LENS_OFFSET;
        flatten(from, to, facing.getAxis(), plane);
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(LENS);
        BlockElementFace element = new BlockElementFace(null, tint, "#lens", new BlockFaceUV(new float[] {0, 0, 4, 4}, 0));
        BakedQuad quad = BAKERY.bakeQuad(from, to, element, sprite, facing, BlockModelRotation.X0_Y0, null, false);
        if (lit) QuadTransformers.settingMaxEmissivity().processInPlace(quad);
        return quad;
    }

    private static void flatten(Vector3f from, Vector3f to, Direction.Axis axis, float plane) {
        switch (axis) {
            case X -> from.x = to.x = plane;
            case Y -> from.y = to.y = plane;
            case Z -> from.z = to.z = plane;
        }
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos,
                                           @NotNull BlockState state, @NotNull ModelData data) {
        Map<Octant, LightCube> cubes = data.get(CopycatLightBlockEntity.CUBES);
        if (cubes == null) return data;
        Map<Octant, ModelData[]> donors = new EnumMap<>(Octant.class);
        cubes.forEach((octant, cube) -> {
            if (!cube.hasMaterial()) return;
            BlockState material = cube.material();
            ModelData[] perFace = new ModelData[6];
            for (Direction side : Direction.values()) {
                CubeView view = new CubeView(level, cubes, octant, side, material, pos);
                perFace[side.ordinal()] = CopycatQuads.donorModel(material).getModelData(view, pos, view.linked(), ModelData.EMPTY);
            }
            donors.put(octant, perFace);
        });
        return data.derive().with(DONOR_DATA, donors).build();
    }

    private static final class CubeView extends FilteredBlockAndTintGetter {
        private final Map<Octant, LightCube> cubes;
        private final Octant octant;
        private final Direction face;
        private final BlockState material;
        private final BlockPos origin;
        private final BlockAndTintGetter level;

        CubeView(BlockAndTintGetter level, Map<Octant, LightCube> cubes, Octant octant, Direction face,
                 BlockState material, BlockPos origin) {
            super(level, target -> true);
            this.level = level;
            this.cubes = cubes;
            this.octant = octant;
            this.face = face;
            this.material = material;
            this.origin = origin;
        }

        @Override
        public BlockState getBlockState(BlockPos target) {
            int[] offset = {target.getX() - origin.getX(), target.getY() - origin.getY(), target.getZ() - origin.getZ()};
            boolean inward = false;
            boolean outward = false;
            BlockPos real = origin;
            Octant sibling = octant;
            for (Direction.Axis axis : Direction.Axis.values()) {
                int step = offset[axis.ordinal()];
                if (step == 0) continue;
                if (octant.bit(axis) == (step > 0 ? 1 : 0)) {
                    if (!faceMatches()) return Blocks.AIR.defaultBlockState();
                    outward = true;
                    real = real.relative(Direction.fromAxisAndDirection(axis, step > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE));
                } else {
                    inward = true;
                }
                sibling = sibling.flip(axis);
            }
            if (outward) {
                BlockState there = level.getBlockState(real);
                int dx = real.getX() - origin.getX();
                int dy = real.getY() - origin.getY();
                int dz = real.getZ() - origin.getZ();
                boolean reaches = Shapes.joinIsNotEmpty(there.getShape(level, real).move(dx, dy, dz),
                        Shapes.create(sibling.box().move(dx, dy, dz)), BooleanOp.AND);
                return reaches ? there : Blocks.AIR.defaultBlockState();
            }
            if (!inward) return level.getBlockState(target);
            LightCube other = cubes.get(sibling);
            return other != null && material.is(other.material().getBlock()) ? material : Blocks.AIR.defaultBlockState();
        }

        BlockState linked() {
            if (!(material.getBlock() instanceof ConnectedPillarBlock)) return material;
            BlockState state = material;
            for (Direction side : Direction.values()) {
                state = ConnectedPillarBlock.setConnection(state, side,
                        getBlockState(origin.relative(side)).is(material.getBlock()));
            }
            return state;
        }

        private boolean faceMatches() {
            Direction.Axis axis = face.getAxis();
            int side = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
            return octant.bit(axis) == side && Arrays.stream(Octant.values())
                    .filter(each -> each.bit(axis) == side)
                    .map(cubes::get)
                    .allMatch(cube -> cube == null || material.is(cube.material().getBlock()));
        }
    }

    @Override
    public @NotNull ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource rand,
                                                      @NotNull ModelData data) {
        Map<Octant, LightCube> cubes = data.get(CopycatLightBlockEntity.CUBES);
        Set<RenderType> types = new HashSet<>();
        types.add(RenderType.cutout());
        if (cubes != null) {
            for (LightCube cube : cubes.values()) {
                BlockState material = donor(cube);
                CopycatQuads.donorModel(material).getRenderTypes(material, rand, ModelData.EMPTY).forEach(types::add);
            }
        }
        return ChunkRenderTypeSet.of(types);
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction face,
                                             @NotNull RandomSource rand) {
        return state == null ? getQuads(null, face, rand, ModelData.EMPTY, null) : Collections.emptyList();
    }

    @Override public boolean useAmbientOcclusion() { return true; }
    @Override public boolean isGui3d() { return true; }
    @Override public boolean usesBlockLight() { return true; }
    @Override public boolean isCustomRenderer() { return false; }
    @Override public @NotNull ItemTransforms getTransforms() { return transforms; }
    @Override public @NotNull ItemOverrides getOverrides() { return OVERRIDES; }

    private static final ItemOverrides OVERRIDES = new ItemOverrides() {
        @Override
        public @Nullable BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level,
                                            @Nullable LivingEntity entity, int seed) {
            Map<Octant, LightCube> cubes = CopycatLightStacks.cubes(stack);
            if (cubes.isEmpty()) return model;
            ModelData data = ModelData.builder().with(CopycatLightBlockEntity.CUBES, cubes).build();
            return new BakedModelWrapper<>(model) {
                @Override
                public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                                                         @NotNull RandomSource rand, @NotNull ModelData ignored,
                                                         @Nullable RenderType renderType) {
                    return originalModel.getQuads(state, side, rand, data, renderType);
                }

                @Override
                public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                                                         @NotNull RandomSource rand) {
                    return getQuads(state, side, rand, ModelData.EMPTY, null);
                }

                @Override
                public @NotNull List<BakedModel> getRenderPasses(@NotNull ItemStack itemStack, boolean fabulous) {
                    return List.of(this);
                }

                @Override
                public @NotNull ItemOverrides getOverrides() {
                    return ItemOverrides.EMPTY;
                }
            };
        }
    };
    @Override
    public @NotNull TextureAtlasSprite getParticleIcon(@NotNull ModelData data) {
        Map<Octant, LightCube> cubes = data.get(CopycatLightBlockEntity.CUBES);
        if (cubes != null) {
            for (LightCube cube : cubes.values()) {
                if (cube.hasMaterial()) return CopycatQuads.donorModel(cube.material()).getParticleIcon(ModelData.EMPTY);
            }
        }
        return particle;
    }

    @Override public @NotNull TextureAtlasSprite getParticleIcon() { return particle; }
}
