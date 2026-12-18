package com.thaumaturgicbases;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Rare finds: when the named table rolls anything, its items take the place of the usual loot. Brushed blocks only hand
 * out one item and a sniffer digs up one seed, so adding to those tables would be lost or doubled. The chances live in
 * the rolled table (data/thaumaturgicbases/loot_table/rare_finds), the targets in the modifier JSON; packs change both.
 */
public final class TBLoot {
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ThaumaturgicBases.MODID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<ReplaceWithTable>> REPLACE_WITH_TABLE =
            MODIFIERS.register("replace_with_table", () -> ReplaceWithTable.CODEC);

    private TBLoot() {
    }

    static void register(IEventBus modBus) {
        MODIFIERS.register(modBus);
    }

    public static final class ReplaceWithTable extends LootModifier {
        static final MapCodec<ReplaceWithTable> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
                .and(ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("table").forGetter(m -> m.table))
                .apply(instance, ReplaceWithTable::new));

        private final ResourceKey<LootTable> table;

        ReplaceWithTable(LootItemCondition[] conditions, int priority, ResourceKey<LootTable> table) {
            super(conditions, priority);
            this.table = table;
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> rolled, LootContext context) {
            ObjectArrayList<ItemStack> found = new ObjectArrayList<>();
            context.getResolver().lookupOrThrow(Registries.LOOT_TABLE).get(table).ifPresent(extra ->
                    extra.value().getRandomItemsRaw(context, LootTable.createStackSplitter(context.getLevel(), found::add)));
            return found.isEmpty() ? rolled : found;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }
}
