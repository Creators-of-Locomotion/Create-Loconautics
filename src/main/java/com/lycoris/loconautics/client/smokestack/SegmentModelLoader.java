package com.lycoris.loconautics.client.smokestack;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.lycoris.loconautics.LoconauticsConstants;
import com.lycoris.loconautics.content.smokestack.StackTrim;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

@OnlyIn(Dist.CLIENT)
public class SegmentModelLoader implements IGeometryLoader<SegmentModelLoader.Geometry> {
    private static final String PART_ROOT = "block/smokestack/segment/";
    private static final int[][] ARM_TURN = new int[6][];

    static {
        ARM_TURN[Direction.UP.ordinal()] = new int[]{0, 0};
        ARM_TURN[Direction.DOWN.ordinal()] = new int[]{180, 0};
        ARM_TURN[Direction.NORTH.ordinal()] = new int[]{90, 0};
        ARM_TURN[Direction.EAST.ordinal()] = new int[]{90, 90};
        ARM_TURN[Direction.SOUTH.ordinal()] = new int[]{90, 180};
        ARM_TURN[Direction.WEST.ordinal()] = new int[]{90, 270};
    }

    @Override
    public Geometry read(JsonObject json, JsonDeserializationContext context) {
        List<Tile> tiles = new ArrayList<>();
        if (json.has("tiles")) {
            for (JsonElement element : GsonHelper.getAsJsonArray(json, "tiles")) {
                JsonObject tile = element.getAsJsonObject();
                int sides = 0;
                for (JsonElement side : GsonHelper.getAsJsonArray(tile, "sides", new JsonArray())) {
                    sides |= 1 << Direction.byName(side.getAsString()).ordinal();
                }
                tiles.add(new Tile(Direction.byName(GsonHelper.getAsString(tile, "face")), sides,
                        GsonHelper.getAsString(tile, "part"), GsonHelper.getAsInt(tile, "x", 0),
                        GsonHelper.getAsInt(tile, "y", 0)));
            }
        }
        return new Geometry(GsonHelper.getAsString(json, "look"), GsonHelper.getAsString(json, "size"),
                GsonHelper.getAsBoolean(json, "flat", false), List.copyOf(tiles));
    }

    public record Tile(Direction face, int sides, String part, int x, int y) {
    }

    public record Geometry(String look, String size, boolean flat, List<Tile> tiles)
            implements IUnbakedGeometry<Geometry> {
        private ResourceLocation part(StackTrim trim, String name) {
            return LoconauticsConstants.id(PART_ROOT + trim.look(look) + "/" + size + "/" + name);
        }

        private Set<String> plainParts() {
            Set<String> names = new LinkedHashSet<>();
            names.add("arm");
            if (flat) {
                names.add("core");
            } else {
                names.add("casing");
                tiles.forEach(tile -> names.add(tile.part()));
            }
            return names;
        }

        @Override
        public void resolveParents(Function<ResourceLocation, UnbakedModel> modelGetter,
                                   IGeometryBakingContext context) {
            for (StackTrim trim : StackTrim.values()) {
                for (String name : plainParts()) {
                    modelGetter.apply(part(trim, name)).resolveParents(modelGetter);
                }
            }
        }

        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                               Function<Material, TextureAtlasSprite> spriteGetter,
                               ModelState modelState, ItemOverrides overrides) {
            SegmentModel.Trimmed[] trims = new SegmentModel.Trimmed[StackTrim.values().length];
            for (StackTrim trim : StackTrim.values()) {
                BakedModel[] arms = new BakedModel[ARM_TURN.length];
                for (int i = 0; i < arms.length; i++) {
                    if (flat && !Direction.from3DDataValue(i).getAxis().isVertical()) {
                        continue;
                    }
                    arms[i] = baker.bake(part(trim, "arm"), BlockModelRotation.by(ARM_TURN[i][0], ARM_TURN[i][1]),
                            spriteGetter);
                }
                BakedModel[] faces = new BakedModel[SegmentModel.faceKeys()];
                BakedModel middle = baker.bake(part(trim, flat ? "core" : "casing"), BlockModelRotation.X0_Y0,
                        spriteGetter);
                if (!flat) {
                    for (Tile tile : tiles) {
                        faces[SegmentModel.tileKey(tile.face(), tile.sides())] =
                                baker.bake(part(trim, tile.part()), BlockModelRotation.by(tile.x(), tile.y()),
                                        spriteGetter);
                    }
                }
                trims[trim.ordinal()] = new SegmentModel.Trimmed(arms, middle, faces);
            }
            LoconauticsConstants.TRACE.info("[SmokestackSegment] baked look={} size={} tiles={}", look, size,
                    tiles.size());
            return new SegmentModel(trims, flat);
        }
    }
}
