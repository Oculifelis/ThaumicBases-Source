package com.thaumaturgicbases.client;

import com.mojang.math.Quadrant;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thaumaturgicbases.ThaumaturgicBases;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RegisterBlockStateModels;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import org.joml.Vector3f;

/**
 * Connected crystal lamps, named in a blockstate as {@code {"type": "thaumaturgicbases:connected_lamp", "tiles": "<folder>"}}
 * with five tiles at {@code <folder>/0..4}: 0 rim on every side, 1 no rim, 2 rim top and bottom (joined sideways),
 * 3 rim left and right (joined up and down), 4 no rim but the inner corner notch.
 *
 * <p>Each face is cut into four quarters. A quarter looks at the lamp beside it along the face's horizontal axis, the
 * one along its vertical axis and the one on the diagonal; only lamps of the same block count, and only when that
 * lamp's face on this side is open. Every quarter of every face is baked once per tile; drawing a block only picks.
 */
public final class ConnectedLampModel {
    public static final Identifier ID = ThaumaturgicBases.id("connected_lamp");
    static final int ISOLATED = 0, ALL = 1, H = 2, V = 3, INNER = 4;

    private ConnectedLampModel() {
    }

    public static void register(RegisterBlockStateModels event) {
        event.registerModel(ID, Unbaked.CODEC);
    }

    public record Unbaked(Identifier tiles) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("tiles").forGetter(Unbaked::tiles)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> codec() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            // sprites only
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            Material.Baked[] mats = new Material.Baked[5];
            for (int i = 0; i < mats.length; i++) {
                mats[i] = baker.materials().get(new Material(tiles.withSuffix("/" + i), true), () -> ID.toString());
            }
            BakedQuad[][][] quads = new BakedQuad[6][4][mats.length];
            int flags = 0;
            for (Direction face : Direction.values()) {
                for (int sv = -1; sv <= 1; sv += 2) {
                    for (int su = -1; su <= 1; su += 2) {
                        float[] b = box(face, su, sv);
                        float[] uv = uv(face, b);
                        CuboidFace cf = new CuboidFace(face, -1, "", new CuboidFace.UVs(uv[0], uv[1], uv[2], uv[3]), Quadrant.R0);
                        for (int s = 0; s < mats.length; s++) {
                            BakedQuad q = FaceBakery.bakeQuad(baker, new Vector3f(b[0], b[1], b[2]), new Vector3f(b[3], b[4], b[5]),
                                    cf, mats[s], face, BlockModelRotation.IDENTITY, null, true, 0);
                            quads[face.get3DDataValue()][quadrant(su, sv)][s] = q;
                            flags |= q.materialInfo().flags();
                        }
                    }
                }
            }
            return new Baked(quads, mats[ISOLATED], flags);
        }
    }

    record Baked(BakedQuad[][][] quads, Material.Baked particle, int flags) implements DynamicBlockStateModel {
        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            @SuppressWarnings("unchecked")
            List<BakedQuad>[] faces = new List[6];
            for (Direction face : Direction.values()) {
                List<BakedQuad> list = new ArrayList<>(4);
                for (int sv = -1; sv <= 1; sv += 2) {
                    for (int su = -1; su <= 1; su += 2) {
                        list.add(quads[face.get3DDataValue()][quadrant(su, sv)][pick(level, pos, state, face, su, sv)]);
                    }
                }
                faces[face.get3DDataValue()] = list;
            }
            parts.add(new Part(faces, particle, flags));
        }

        /** Without a world (falling blocks, item frames): the single lamp. */
        @Override
        public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
            @SuppressWarnings("unchecked")
            List<BakedQuad>[] faces = new List[6];
            for (Direction face : Direction.values()) {
                List<BakedQuad> list = new ArrayList<>(4);
                for (int q = 0; q < 4; q++) {
                    list.add(quads[face.get3DDataValue()][q][ISOLATED]);
                }
                faces[face.get3DDataValue()] = list;
            }
            parts.add(new Part(faces, particle, flags));
        }

        @Override
        @SuppressWarnings("deprecation")
        public Material.Baked particleMaterial() {
            return particle;
        }

        @Override
        @SuppressWarnings("deprecation")
        public int materialFlags() {
            return flags;
        }
    }

    record Part(List<BakedQuad>[] faces, Material.Baked particle, int flags) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(Direction side) {
            return side == null ? List.of() : faces[side.get3DDataValue()];
        }

        @Override
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public Material.Baked particleMaterial() {
            return particle;
        }

        @Override
        public int materialFlags() {
            return flags;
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
