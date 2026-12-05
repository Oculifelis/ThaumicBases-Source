package com.thaumaturgicbases.block;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * The Redlon stem grows a Block of Redstone. A ripe stem only tries to set fruit on one random tick in four,
 * as in the original, and it sparkles like redstone. The stem stands on {@code stemSupport} and sets fruit on
 * {@code fruitSupport}; 1.21.1 stems have no support tags, so the growth step is written out here.
 */
public class RedlonStemBlock extends StemBlock {
    private final ResourceKey<Block> fruit;
    private final ResourceKey<Block> attachedStem;
    private final TagKey<Block> stemSupport;
    private final TagKey<Block> fruitSupport;

    public RedlonStemBlock(ResourceKey<Block> fruit, ResourceKey<Block> attachedStem, ResourceKey<Item> seed,
                           TagKey<Block> stemSupport, TagKey<Block> fruitSupport, Properties properties) {
        super(fruit, attachedStem, seed, properties);
        this.fruit = fruit;
        this.attachedStem = attachedStem;
        this.stemSupport = stemSupport;
        this.fruitSupport = fruitSupport;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(stemSupport);
    }

    /** Vanilla CropBlock.getGrowthSpeed (protected there; StemBlock reaches it from the same package). */
    private static float growthSpeed(BlockState blockState, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        Block block = blockState.getBlock();
        float f = 1.0F;
        BlockPos below = pos.below();
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                float f1 = 0.0F;
                BlockState soil = level.getBlockState(below.offset(i, 0, j));
                net.neoforged.neoforge.common.util.TriState decision = soil.canSustainPlant(level, below.offset(i, 0, j), Direction.UP, blockState);
                if (decision.isDefault() ? soil.getBlock() instanceof net.minecraft.world.level.block.FarmBlock : decision.isTrue()) {
                    f1 = 1.0F;
                    if (soil.isFertile(level, pos.offset(i, 0, j))) {
                        f1 = 3.0F;
                    }
                }
                if (i != 0 || j != 0) {
                    f1 /= 4.0F;
                }
                f += f1;
            }
        }
        BlockPos north = pos.north();
        BlockPos south = pos.south();
        BlockPos west = pos.west();
        BlockPos east = pos.east();
        boolean ew = level.getBlockState(west).is(block) || level.getBlockState(east).is(block);
        boolean ns = level.getBlockState(north).is(block) || level.getBlockState(south).is(block);
        if (ew && ns) {
            f /= 2.0F;
        } else if (level.getBlockState(west.north()).is(block) || level.getBlockState(east.north()).is(block)
                || level.getBlockState(east.south()).is(block) || level.getBlockState(west.south()).is(block)) {
            f /= 2.0F;
        }
        return f;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(AGE) == MAX_AGE && random.nextInt(4) != 0) {
            return;
        }
        if (!level.isAreaLoaded(pos, 1) || level.getRawBrightness(pos, 0) < 9) {
            return;
        }
        float f = growthSpeed(state, level, pos);
        if (!CommonHooks.canCropGrow(level, pos, state, random.nextInt((int) (25.0F / f) + 1) == 0)) {
            return;
        }
        int age = state.getValue(AGE);
        if (age < MAX_AGE) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 2);
        } else {
            Direction direction = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            BlockPos target = pos.relative(direction);
            if (level.isEmptyBlock(target) && level.getBlockState(target.below()).is(fruitSupport)) {
                Registry<Block> registry = level.registryAccess().registryOrThrow(Registries.BLOCK);
                Optional<Block> fruitBlock = registry.getOptional(fruit);
                Optional<Block> attached = registry.getOptional(attachedStem);
                if (fruitBlock.isPresent() && attached.isPresent()) {
                    level.setBlockAndUpdate(target, fruitBlock.get().defaultBlockState());
                    level.setBlockAndUpdate(pos, attached.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, direction));
                }
            }
        }
        CommonHooks.fireCropGrowPost(level, pos, state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) {
            level.addParticle(DustParticleOptions.REDSTONE, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble() * 0.5,
                    pos.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
        }
    }
}
