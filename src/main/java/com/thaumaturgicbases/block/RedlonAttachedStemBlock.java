package com.thaumaturgicbases.block;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The Redlon stem bent toward its fruit; it stands on the same soil tag as the growing stem. */
public class RedlonAttachedStemBlock extends AttachedStemBlock {
    private final TagKey<Block> support;

    public RedlonAttachedStemBlock(ResourceKey<Block> stem, ResourceKey<Block> fruit, ResourceKey<Item> seed, TagKey<Block> support,
                                   Properties properties) {
        super(stem, fruit, seed, properties);
        this.support = support;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(support);
    }
}
