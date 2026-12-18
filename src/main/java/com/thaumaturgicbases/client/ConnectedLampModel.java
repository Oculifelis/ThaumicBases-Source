package com.thaumaturgicbases.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.thaumaturgicbases.ThaumaturgicBases;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Connected crystal lamps. 1.21.1: a block model {@code {"loader": "thaumaturgicbases:connected_lamp", "tiles": "<folder>"}}
 * (tools/tbgen/to_1211.py writes one per lamp from the 26.1.2 blockstate) with five tiles at {@code <folder>/0..4}:
 * 0 rim on every side, 1 no rim, 2 rim top and bottom (joined sideways), 3 rim left and right (joined up and down),
 * 4 no rim but the inner corner notch.
 *
 * <p>Each face is cut into four quarters. A quarter looks at the lamp beside it along the face's horizontal axis, the
 * one along its vertical axis and the one on the diagonal; only lamps of the same block count, and only when that
 * lamp's face on this side is open. Every quarter of every face is baked once per tile; the picks are worked out in
 * {@code getModelData} when the chunk is built, and drawing only looks them up.
 */
public final class ConnectedLampModel {
    public static final ResourceLocation ID = ThaumaturgicBases.id("connected_lamp");
    static final int ISOLATED = 0, ALL = 1, H = 2, V = 3, INNER = 4;
    /** Tile per face and quarter, index {@code face * 4 + quadrant}. */
    static final ModelProperty<byte[]> PICKS = new ModelProperty<>();

    private ConnectedLampModel() {
    }

    public static void register(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ID, Loader.INSTANCE);
    }

    enum Loader implements IGeometryLoader<Unbaked> {
        INSTANCE;

        @Override
        public Unbaked read(JsonObject json, JsonDeserializationContext context) {
            return new Unbaked(ResourceLocation.parse(json.get("tiles").getAsString()));
        }
    }

    public record Unbaked(ResourceLocation tiles) implements IUnbakedGeometry<Unbaked> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                ModelState state, ItemOverrides overrides) {
            TextureAtlasSprite[] tiles = new TextureAtlasSprite[5];
            for (int i = 0; i < tiles.length; i++) {
                tiles[i] = sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, this.tiles.withSuffix("/" + i)));
            }
            FaceBakery bakery = new FaceBakery();
            BakedQuad[][][] quads = new BakedQuad[6][4][tiles.length];
            for (Direction face : Direction.values()) {
                for (int sv = -1; sv <= 1; sv += 2) {
                    for (int su = -1; su <= 1; su += 2) {
                        float[] b = box(face, su, sv);
                        BlockElementFace ef = new BlockElementFace(face, -1, "", new BlockFaceUV(uv(face, b), 0));
                        for (int s = 0; s < tiles.length; s++) {
                            quads[face.get3DDataValue()][quadrant(su, sv)][s] = bakery.bakeQuad(new Vector3f(b[0], b[1], b[2]),
                                    new Vector3f(b[3], b[4], b[5]), ef, tiles[s], face, BlockModelRotation.X0_Y0, null, true);
                        }
                    }
                }
            }
            return new Baked(quads, tiles[ISOLATED]);
        }
    }

    record Baked(BakedQuad[][][] quads, TextureAtlasSprite particle) implements IDynamicBakedModel {
        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
            byte[] picks = new byte[24];
            for (Direction face : Direction.values()) {
                for (int sv = -1; sv <= 1; sv += 2) {
                    for (int su = -1; su <= 1; su += 2) {
                        picks[face.get3DDataValue() * 4 + quadrant(su, sv)] = (byte) pick(level, pos, state, face, su, sv);
                    }
                }
            }
            return modelData.derive().with(PICKS, picks).build();
        }

        /** Without picks (items, falling blocks): the single lamp. */
        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand, ModelData data,
                @Nullable RenderType renderType) {
            if (side == null) return List.of();
            byte[] picks = data.get(PICKS);
            List<BakedQuad> list = new ArrayList<>(4);
            for (int q = 0; q < 4; q++) {
                list.add(quads[side.get3DDataValue()][q][picks == null ? ISOLATED : picks[side.get3DDataValue() * 4 + q]]);
            }
            return list;
        }

        @Override
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return particle;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }

    /** The face's horizontal texture axis in the world: X for north, south, up and down, Z for east and west. */
    static Direction.Axis uAxis(Direction face) {
        return face.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    /** The face's vertical texture axis in the world: Y for the four sides, Z for up and down. */
    static Direction.Axis vAxis(Direction face) {
        return face.getAxis() == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
    }

    /** Tile for one quarter; su and sv are -1 or +1, the half of the face along U and V (world directions). */
    static int pick(BlockAndTintGetter level, BlockPos pos, BlockState self, Direction face, int su, int sv) {
        Direction du = Direction.fromAxisAndDirection(uAxis(face), su > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        Direction dv = Direction.fromAxisAndDirection(vAxis(face), sv > 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE);
        boolean u = joins(level, pos.relative(du), self, face);
        boolean v = joins(level, pos.relative(dv), self, face);
        if (u && v) {
            return joins(level, pos.relative(du).relative(dv), self, face) ? ALL : INNER;
        }
        return u ? H : v ? V : ISOLATED;
    }

    private static boolean joins(BlockAndTintGetter level, BlockPos at, BlockState self, Direction face) {
        return level.getBlockState(at).getBlock() == self.getBlock() && level.getBlockState(at.relative(face)).getBlock() != self.getBlock();
    }

    static int quadrant(int su, int sv) {
        return (su > 0 ? 1 : 0) + (sv > 0 ? 2 : 0);
    }

    /** The quarter's box in model units: {minX, minY, minZ, maxX, maxY, maxZ}. */
    static float[] box(Direction face, int su, int sv) {
        float[] from = {0, 0, 0}, to = {16, 16, 16};
        int u = uAxis(face).ordinal(), v = vAxis(face).ordinal();
        from[u] = su > 0 ? 8 : 0;
        to[u] = su > 0 ? 16 : 8;
        from[v] = sv > 0 ? 8 : 0;
        to[v] = sv > 0 ? 16 : 8;
        return new float[] {from[0], from[1], from[2], to[0], to[1], to[2]};
    }

    /** The sprite area a box face shows, as vanilla fills in a face with no "uv": {u0, v0, u1, v1}. */
    static float[] uv(Direction face, float[] b) {
        return switch (face) {
            case DOWN -> new float[] {b[0], 16 - b[5], b[3], 16 - b[2]};
            case UP -> new float[] {b[0], b[2], b[3], b[5]};
            case NORTH -> new float[] {16 - b[3], 16 - b[4], 16 - b[0], 16 - b[1]};
            case SOUTH -> new float[] {b[0], 16 - b[4], b[3], 16 - b[1]};
            case WEST -> new float[] {b[2], 16 - b[4], b[5], 16 - b[1]};
            case EAST -> new float[] {16 - b[5], 16 - b[4], 16 - b[2], 16 - b[1]};
        };
    }
}
