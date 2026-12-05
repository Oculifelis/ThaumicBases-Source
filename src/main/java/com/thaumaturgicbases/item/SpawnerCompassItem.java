package com.thaumaturgicbases.item;

import com.thaumaturgicbases.ThaumaturgicBases;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * TB 1.8 ItemSpawnerCompass: points to the nearest block in {@code #thaumaturgicbases:spawner_compass_targets} within
 * {@link #CHUNK_RADIUS} loaded chunks. The target is kept in the vanilla lodestone tracker component (untracked), so the
 * item model's {@code minecraft:compass} lodestone needle does the pointing; with no target in range it spins.
 */
public class SpawnerCompassItem extends Item {
    public static final TagKey<Block> TARGETS = TagKey.create(Registries.BLOCK, ThaumaturgicBases.id("spawner_compass_targets"));
    private static final int CHUNK_RADIUS = 4;

    public SpawnerCompassItem(Properties props) {
        super(props);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level world, Entity entity, int slot, boolean selected) {
        if (!(world instanceof ServerLevel level) || (entity.tickCount + entity.getId()) % 20 != 0) return;
        Optional<GlobalPos> target = nearest(level, entity.blockPosition()).map(p -> GlobalPos.of(level.dimension(), p));
        LodestoneTracker old = stack.get(DataComponents.LODESTONE_TRACKER);
        if (target.isEmpty()) {
            if (old != null) stack.remove(DataComponents.LODESTONE_TRACKER);
        } else if (old == null || !old.target().equals(target)) {
            stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(target, false));
        }
    }

    private static Optional<BlockPos> nearest(ServerLevel level, BlockPos from) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        int cx = from.getX() >> 4, cz = from.getZ() >> 4;
        for (int x = cx - CHUNK_RADIUS; x <= cx + CHUNK_RADIUS; x++) {
            for (int z = cz - CHUNK_RADIUS; z <= cz + CHUNK_RADIUS; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!be.getBlockState().is(TARGETS)) continue;
                    double d = be.getBlockPos().distSqr(from);
                    if (d < bestDist) {
                        bestDist = d;
                        best = be.getBlockPos();
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
