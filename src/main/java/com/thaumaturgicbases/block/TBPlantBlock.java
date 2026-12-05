package com.thaumaturgicbases.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thaumaturgicbases.TBDataMaps;
import net.minecraft.core.registries.Registries;
import java.util.Optional;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * TB's BlockTBPlant and its simple subclasses. Every plant uses age 0-7; a 4-stage plant moves two ages per stage, so
 * its models (and the original's growth timing) follow {@link #stage}. Drops come from the block's loot table.
 * Right-clicking a ripe plant drops its loot in place (minus one seed unless {@link Spec#keepSeed}) and replants it.
 */
public class TBPlantBlock extends CropBlock {
    private static final VoxelShape BUSH = Block.box(4, 0, 4, 12, 12, 12);

    public record Spec(int stages, int delay, TagKey<Block> soil, boolean harvest, boolean keepSeed,
                       boolean spreads, Optional<TagKey<Block>> bedding, boolean sturdySoil, int bonemeal) {
        private static final Codec<Integer> STAGES = Codec.INT.validate(n -> n == 4 || n == 8 ? DataResult.success(n)
                : DataResult.error(() -> "A crop has four or eight growth stages"));
        public static final Codec<Spec> CODEC = RecordCodecBuilder.create(i -> i.group(
                STAGES.fieldOf("stages").forGetter(Spec::stages),
                Codec.intRange(0, 1000000).fieldOf("delay").forGetter(Spec::delay),
                TagKey.codec(Registries.BLOCK).fieldOf("soil").forGetter(Spec::soil),
                Codec.BOOL.optionalFieldOf("harvest", true).forGetter(Spec::harvest),
                Codec.BOOL.optionalFieldOf("keep_seed", false).forGetter(Spec::keepSeed),
                Codec.BOOL.optionalFieldOf("spreads", false).forGetter(Spec::spreads),
                TagKey.codec(Registries.BLOCK).optionalFieldOf("bedding").forGetter(Spec::bedding),
                Codec.BOOL.optionalFieldOf("sturdy_soil", false).forGetter(Spec::sturdySoil),
                Codec.intRange(1, 8).optionalFieldOf("bonemeal", 3).forGetter(Spec::bonemeal)
        ).apply(i, Spec::new));
    }

    private final boolean cropShape;
    private final Supplier<? extends ItemLike> seed;
    private final MapCodec<TBPlantBlock> codec = MapCodec.unit(this);

    public TBPlantBlock(boolean cropShape, Supplier<? extends ItemLike> seed, Properties properties) {
        super(properties);
        this.cropShape = cropShape;
        this.seed = seed;
    }

    @Override
    public MapCodec<? extends CropBlock> codec() {
        return codec;
    }

    public @Nullable Spec spec() {
        return builtInRegistryHolder().getData(TBDataMaps.CROP_GROWTH);
    }

    /** Growth stage (0 .. stages-1) shown for an age. */
    public static int stage(int age, int stages) {
        return age >= 7 ? stages - 1 : Math.min(stages - 1, age * stages / 8);
    }

    private static int ageOfStage(int stage, Spec spec) {
        return stage >= spec.stages - 1 ? 7 : stage * 8 / spec.stages;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return seed.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return cropShape ? super.getShape(state, level, pos, context) : BUSH;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        Spec spec = spec();
        return spec != null && (spec.sturdySoil ? state.isFaceSturdy(level, pos, Direction.UP) : state.is(spec.soil));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        if (!mayPlaceOn(level.getBlockState(below), level, below)) {
            return false;
        }
        Spec spec = spec();
        return spec != null && (spec.bedding.isEmpty() || level.getBlockState(below.below()).is(spec.bedding.get()));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        // Block states cache this flag before world data loads. Decide whether to spread inside the tick.
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Spec spec = spec();
        if (spec == null || !level.isAreaLoaded(pos, 1)) {
            return;
        }
        if (isMaxAge(state)) {
            if (spec.spreads) {
                spread(level, pos, random);
            }
            return;
        }
        if (level.getRawBrightness(pos.above(), 0) >= 9) {
            float f = getGrowthSpeed(state, level, pos);
            boolean grow = random.nextInt((int) (spec.delay / f) + 1) == 0;
            if (net.neoforged.neoforge.common.CommonHooks.canCropGrow(level, pos, state, grow)) {
                level.setBlock(pos, getStateForAge(ageOfStage(stage(getAge(state), spec.stages) + 1, spec)), Block.UPDATE_CLIENTS);
                net.neoforged.neoforge.common.CommonHooks.fireCropGrowPost(level, pos, state);
            }
        }
    }

    private void spread(ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos side = pos.relative(Direction.Plane.HORIZONTAL.getRandomDirection(random));
        for (int dy = 1; dy >= -1; dy--) {
            BlockPos target = side.above(dy);
            if (level.isEmptyBlock(target) && mayPlaceOn(level.getBlockState(target.below()), level, target.below())) {
                level.setBlockAndUpdate(target, defaultBlockState());
                return;
            }
        }
    }

    @Override
    public void growCrops(Level level, BlockPos pos, BlockState state) {
        Spec spec = spec();
        if (spec == null) return;
        int stage = stage(getAge(state), spec.stages) + 1 + level.getRandom().nextInt(spec.bonemeal);
        level.setBlock(pos, getStateForAge(ageOfStage(Math.min(stage, spec.stages - 1), spec)), Block.UPDATE_CLIENTS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Spec spec = spec();
        if (spec == null || !spec.harvest || !isMaxAge(state)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            List<ItemStack> drops = Block.getDrops(state, server, pos, null, player, player.getMainHandItem());
            boolean seedTaken = spec.keepSeed;
            for (ItemStack drop : drops) {
                if (!seedTaken && drop.is(seed.get().asItem())) {
                    drop.shrink(1);
                    seedTaken = true;
                }
                if (!drop.isEmpty()) {
                    Block.popResource(level, pos, drop);
                }
            }
            level.setBlock(pos, getStateForAge(0), Block.UPDATE_CLIENTS);
        }
        return InteractionResult.SUCCESS;
    }
}
