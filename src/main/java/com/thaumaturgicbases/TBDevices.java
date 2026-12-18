package com.thaumaturgicbases;

import com.leclowndu93150.thaumaturge.content.essentia.smeltery.BlockSmelter;
import com.thaumaturgicbases.block.AdvancedFurnaceBlock;
import com.thaumaturgicbases.block.AdvancedFurnaceBlockEntity;
import com.thaumaturgicbases.block.CryingObeliskBlock;
import com.thaumaturgicbases.block.DeconstructorBlock;
import com.thaumaturgicbases.block.DeconstructorBlockEntity;
import com.thaumaturgicbases.block.FireBowlBlock;
import com.thaumaturgicbases.block.FireBowlBlockEntity;
import com.thaumaturgicbases.block.OverchanterBlock;
import com.thaumaturgicbases.block.OverchanterBlockEntity;
import com.thaumaturgicbases.block.RelocatorBlock;
import com.thaumaturgicbases.block.RelocatorBlockEntity;
import com.thaumaturgicbases.block.TBAnvilBlock;
import com.thaumaturgicbases.entity.AvoidFireBowlGoal;
import com.thaumaturgicbases.menu.TBAnvilMenu;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Phase 4 devices (TB.AdvAlc, TB.CryingObs, TB.Relocator, the anvils, TB.Campfire, TB.Brazier, TB.EntityDec, TB.Overchanter). */
public final class TBDevices {
    static {
        TBConfig.enter(TBConfig.Feature.ADVANCED_ALCHEMICAL_FURNACE);
    }

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ThaumaturgicBases.MODID);
    /** Mobs that get {@link AvoidFireBowlGoal}: TB scared every IMob creature. */
    public static final TagKey<EntityType<?>> FEARS_FIRE = TagKey.create(Registries.ENTITY_TYPE, ThaumaturgicBases.id("fears_fire"));

    public static final DeferredBlock<AdvancedFurnaceBlock> ADVANCED_FURNACE = TBRegistry.block("advanced_alchemical_furnace", AdvancedFurnaceBlock::new,
            p -> p.mapColor(MapColor.STONE).strength(2.0F, 3.0F).sound(SoundType.STONE).requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(BlockSmelter.LIT) ? 12 : 0));
    static {
        TBConfig.scope(TBConfig.Feature.CRYING_OBSIDIAN);
    }

    public static final DeferredBlock<CryingObeliskBlock> CRYING_OBSIDIAN = TBRegistry.block("crying_obsidian", CryingObeliskBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(10.0F, 10.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().lightLevel(s -> 6));
    static {
        TBConfig.scope(TBConfig.Feature.RELOCATORS);
    }

    public static final DeferredBlock<RelocatorBlock> RELOCATOR = TBRegistry.block("relocator", p -> new RelocatorBlock(p, false), TBDevices::relocator);
    public static final DeferredBlock<RelocatorBlock> INVERSE_RELOCATOR = TBRegistry.block("inverse_relocator", p -> new RelocatorBlock(p, true), TBDevices::relocator);
    static {
        TBConfig.scope(TBConfig.Feature.ANVILS);
    }

    public static final DeferredBlock<TBAnvilBlock> THAUMIC_ANVIL = TBRegistry.block("thaumic_anvil", p -> new TBAnvilBlock(p, false),
            p -> p.mapColor(MapColor.METAL).strength(6.0F, 16.0F).sound(SoundType.ANVIL).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<TBAnvilBlock> VOID_ANVIL = TBRegistry.block("void_anvil", p -> new TBAnvilBlock(p, true),
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(2.0F, 45.0F).sound(SoundType.ANVIL).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    static {
        TBConfig.scope(TBConfig.Feature.FIRE_BOWLS);
    }

    public static final DeferredBlock<FireBowlBlock> CAMPFIRE = TBRegistry.block("campfire", p -> new FireBowlBlock(p, false),
            p -> p.mapColor(MapColor.WOOD).strength(1.0F).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> s.getValue(FireBowlBlock.LIT) ? 15 : 0));
    public static final DeferredBlock<FireBowlBlock> BRAZIER = TBRegistry.block("brazier", p -> new FireBowlBlock(p, true),
            p -> p.mapColor(MapColor.STONE).strength(1.0F).sound(SoundType.STONE).noOcclusion().lightLevel(s -> s.getValue(FireBowlBlock.LIT) ? 15 : 0));
    static {
        TBConfig.scope(TBConfig.Feature.ENTITY_DECONSTRUCTOR);
    }

    public static final DeferredBlock<DeconstructorBlock> ENTITY_DECONSTRUCTOR = TBRegistry.block("entity_deconstructor", DeconstructorBlock::new,
            p -> p.mapColor(MapColor.GOLD).strength(1.0F).sound(SoundType.STONE).noOcclusion());
    static {
        TBConfig.scope(TBConfig.Feature.OVERCHANTER);
    }

    public static final DeferredBlock<OverchanterBlock> OVERCHANTER = TBRegistry.block("overchanter", OverchanterBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(5.0F, 5.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 7));

    static {
        TBConfig.scope(null);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AdvancedFurnaceBlockEntity>> ADVANCED_FURNACE_BE =
            TBRegistry.gated(BLOCK_ENTITIES, TBConfig.Feature.ADVANCED_ALCHEMICAL_FURNACE, "advanced_alchemical_furnace", () -> BlockEntityType.Builder.of(AdvancedFurnaceBlockEntity::new, ADVANCED_FURNACE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RelocatorBlockEntity>> RELOCATOR_BE =
            TBRegistry.gated(BLOCK_ENTITIES, TBConfig.Feature.RELOCATORS, "relocator", () -> BlockEntityType.Builder.of(RelocatorBlockEntity::new, RELOCATOR.get(), INVERSE_RELOCATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FireBowlBlockEntity>> FIRE_BOWL_BE =
            TBRegistry.gated(BLOCK_ENTITIES, TBConfig.Feature.FIRE_BOWLS, "fire_bowl", () -> BlockEntityType.Builder.of(FireBowlBlockEntity::new, CAMPFIRE.get(), BRAZIER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeconstructorBlockEntity>> DECONSTRUCTOR_BE =
            TBRegistry.gated(BLOCK_ENTITIES, TBConfig.Feature.ENTITY_DECONSTRUCTOR, "entity_deconstructor", () -> BlockEntityType.Builder.of(DeconstructorBlockEntity::new, ENTITY_DECONSTRUCTOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OverchanterBlockEntity>> OVERCHANTER_BE =
            TBRegistry.gated(BLOCK_ENTITIES, TBConfig.Feature.OVERCHANTER, "overchanter", () -> BlockEntityType.Builder.of(OverchanterBlockEntity::new, OVERCHANTER.get()).build(null));

    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ThaumaturgicBases.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<AnvilMenu>> THAUMIC_ANVIL_MENU = anvilMenu(THAUMIC_ANVIL);
    public static final DeferredHolder<MenuType<?>, MenuType<AnvilMenu>> VOID_ANVIL_MENU = anvilMenu(VOID_ANVIL);

    private static DeferredHolder<MenuType<?>, MenuType<AnvilMenu>> anvilMenu(DeferredBlock<TBAnvilBlock> block) {
        return TBRegistry.gated(MENUS, TBConfig.Feature.ANVILS, block.getId().getPath(), () -> new MenuType<>(
                (id, inv) -> new TBAnvilMenu(id, inv, ContainerLevelAccess.NULL, block.get()), FeatureFlags.DEFAULT_FLAGS));
    }

    private TBDevices() {
    }

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties relocator(net.minecraft.world.level.block.state.BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.WOOD).strength(2.5F, 15.0F).sound(SoundType.WOOD);
    }

    static void register(IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        if (TBConfig.enabled(TBConfig.Feature.FIRE_BOWLS)) NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, event -> {
            if (!event.getLevel().isClientSide() && event.getEntity() instanceof PathfinderMob mob && mob.getType().builtInRegistryHolder().is(FEARS_FIRE)) {
                mob.goalSelector.addGoal(1, new AvoidFireBowlGoal(mob));
            }
        });
    }
    static {
        TBConfig.leave();
    }
}
