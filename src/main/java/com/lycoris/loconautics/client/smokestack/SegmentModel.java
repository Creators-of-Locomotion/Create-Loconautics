package com.lycoris.loconautics.client.smokestack;

import com.lycoris.loconautics.content.smokestack.SmokestackSegmentBlock;
import com.lycoris.loconautics.content.smokestack.StackTrim;
import com.lycoris.loconautics.content.smokestack.TrimmedSmokestackBlock;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;

@OnlyIn(Dist.CLIENT)
public class SegmentModel implements IDynamicBakedModel {
    private static final int SIDES = 6;
    private static final int SLOTS = SIDES + 1;
    private static final int DEFAULT_MASK = 1 << Direction.UP.ordinal() | 1 << Direction.DOWN.ordinal();
    private static final int FACE_KEYS = SIDES * 64;

    public record Trimmed(BakedModel[] arms, BakedModel middle, BakedModel[] faces) {
    }

    private final Trimmed[] trims;
    private final boolean flat;
    private final AtomicReferenceArray<List<BakedQuad>> cache =
            new AtomicReferenceArray<>(StackTrim.values().length * 64 * SLOTS);

    public SegmentModel(Trimmed[] trims, boolean flat) {
        this.trims = trims;
        this.flat = flat;
    }

    static int faceKeys() {
        return FACE_KEYS;
    }

    static int tileKey(Direction face, int sides) {
        return face.ordinal() * 64 + sides;
    }

    private static int around(Direction face) {
        int bits = 0;
        for (Direction dir : Direction.values()) {
            if (dir.getAxis() != face.getAxis()) {
                bits |= 1 << dir.ordinal();
            }
        }
        return bits;
    }

    private static boolean has(int mask, Direction dir) {
        return (mask & 1 << dir.ordinal()) != 0;
    }

    private static boolean junction(int mask) {
        for (Direction.Axis axis : Direction.Axis.values()) {
            int open = 0;
            for (Direction dir : Direction.values()) {
                if (dir.getAxis() != axis && has(mask, dir)) {
                    open++;
                }
            }
            if (open >= 3) {
                return true;
            }
        }
        return false;
    }

    private List<BakedQuad> build(Trimmed trim, int mask, @Nullable Direction side, RandomSource rand) {
        List<BakedQuad> quads = new ArrayList<>();
        for (Direction dir : Direction.values()) {
            if (has(mask, dir) && (!flat || dir.getAxis().isVertical())) {
                quads.addAll(trim.arms()[dir.ordinal()].getQuads(null, side, rand));
            }
        }
        if (flat || junction(mask)) {
            quads.addAll(trim.middle().getQuads(null, side, rand));
        }
        if (!flat) {
            for (Direction face : Direction.values()) {
                if (has(mask, face)) {
                    continue;
                }
                BakedModel tile = trim.faces()[tileKey(face, mask & around(face))];
                if (tile != null) {
                    quads.addAll(tile.getQuads(null, side, rand));
                }
            }
        }
        return List.copyOf(quads);
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
                                             @NotNull RandomSource rand, @NotNull ModelData data,
                                             @Nullable RenderType renderType) {
        if (renderType != null && state != null && !getRenderTypes(state, rand, data).contains(renderType)) {
            return List.of();
        }
        StackTrim trim = StackTrim.NONE;
        int mask = DEFAULT_MASK;
        if (state != null && state.hasProperty(PipeBlock.UP)) {
            trim = state.getValue(TrimmedSmokestackBlock.TRIM);
            mask = SmokestackSegmentBlock.connections(state);
        }
        int slot = side == null ? SIDES : side.ordinal();
        int key = (trim.ordinal() * 64 + mask) * SLOTS + slot;
        List<BakedQuad> quads = cache.get(key);
        if (quads == null) {
            quads = build(trims[trim.ordinal()], mask, side, rand);
            cache.set(key, quads);
        }
        return quads;
    }

    private BakedModel first() {
        return trims[StackTrim.NONE.ordinal()].arms()[Direction.UP.ordinal()];
    }

    @Override
    public @NotNull ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource rand,
                                                      @NotNull ModelData data) {
        return first().getRenderTypes(state, rand, ModelData.EMPTY);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return first().useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return first().isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return first().usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public @NotNull ItemTransforms getTransforms() {
        return first().getTransforms();
    }

    @Override
    public @NotNull ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }

    @Override
    public @NotNull TextureAtlasSprite getParticleIcon() {
        return first().getParticleIcon();
    }
}
