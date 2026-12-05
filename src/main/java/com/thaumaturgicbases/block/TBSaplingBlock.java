package com.thaumaturgicbases.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** TB's saplings; the nether and ender ones also take root on their own dimension's blocks. */
public class TBSaplingBlock extends SaplingBlock {
    private final @Nullable TagKey<Block> extraSoil;

    public TBSaplingBlock(TreeGrower grower, @Nullable TagKey<Block> extraSoil, Properties properties) {
        super(grower, properties);
        this.extraSoil = extraSoil;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || extraSoil != null && state.is(extraSoil);
    }

    /**
     * The 26.1.2 nether and ender trees have an empty below_trunk_provider, so the block under the trunk stays as it was.
     * 1.21.1 trees always put dirt there unless it already is dirt; put the old block back when that happened.
     */
    @Override
    public void advanceTree(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (extraSoil == null) {
            super.advanceTree(level, pos, state, random);
            return;
        }
        BlockPos below = pos.below();
        BlockState before = level.getBlockState(below);
        super.advanceTree(level, pos, state, random);
        BlockState after = level.getBlockState(below);
        if (after != before && after.is(Blocks.DIRT)) level.setBlock(below, before, Block.UPDATE_ALL);
    }
}
