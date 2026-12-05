package com.thaumaturgicbases.block;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.wands.EntityAspectOrb;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.thaumaturgicbases.TBDataMaps;
import net.minecraft.core.Holder;
import net.minecraft.resources.RegistryFixedCodec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.state.BlockState;

/** TB's Primal Shroom: once ripe, breaking it bursts into 8-20 single primal aspect orbs. */
public class AshroomBlock extends TBPlantBlock {
    public record Harvest(List<Holder<IAspect>> aspects, int minimum, double extra, int value) {
        public static final Codec<Harvest> CODEC = RecordCodecBuilder.create(i -> i.group(
                RegistryFixedCodec.create(IAspect.REGISTRY_KEY).listOf().fieldOf("aspects").forGetter(Harvest::aspects),
                Codec.intRange(0, 1024).fieldOf("minimum").forGetter(Harvest::minimum),
                Codec.doubleRange(0, 1024).fieldOf("extra").forGetter(Harvest::extra),
                Codec.intRange(1, 32767).optionalFieldOf("orb_value", 1).forGetter(Harvest::value)
        ).apply(i, Harvest::new));
    }

    public AshroomBlock(boolean cropShape, Supplier<? extends ItemLike> seed, Properties properties) {
        super(cropShape, seed, properties);
    }

    @Override
    protected void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, boolean dropExperience) {
        super.spawnAfterBreak(state, level, pos, tool, dropExperience);
        Harvest harvest = builtInRegistryHolder().getData(TBDataMaps.ASHROOM_HARVEST);
        if (!isMaxAge(state) || harvest == null || harvest.aspects().isEmpty()) {
            return;
        }
        int count = harvest.minimum() + (int) Math.round(level.getRandom().nextDouble() * harvest.extra());
        for (int i = 0; i < count; i++) {
            ResourceKey<IAspect> aspect = harvest.aspects().get(level.getRandom().nextInt(harvest.aspects().size())).unwrapKey().orElseThrow();
            level.addFreshEntity(new EntityAspectOrb(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, aspect, harvest.value()));
        }
    }
}
