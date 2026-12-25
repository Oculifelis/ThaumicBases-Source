package com.oculifelis.checks.thaumaturgicbases;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.casters.ICaster;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaList;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.content.entity.champion.ChampionHelper;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.authlib.GameProfile;
import com.thaumaturgicbases.TBBloodyMess;
import com.thaumaturgicbases.TBComponents;
import com.thaumaturgicbases.TBDevices;
import com.thaumaturgicbases.TBRegistry;
import com.thaumaturgicbases.TBTobacco;
import com.thaumaturgicbases.block.DeconstructorBlockEntity;
import com.thaumaturgicbases.entity.AvoidFireBowlGoal;
import com.thaumaturgicbases.item.SmokingPipeItem;
import com.thaumaturgicbases.revolver.AmmoJarMenu;
import com.thaumaturgicbases.revolver.RevolverBullet;
import com.thaumaturgicbases.revolver.RevolverItem;
import com.thaumaturgicbases.revolver.TBRevolver;
import com.thaumaturgicbases.spell.ActivationEffect;
import com.thaumaturgicbases.spell.DrainEffect;
import com.thaumaturgicbases.spell.ExperienceEffect;
import com.thaumaturgicbases.spell.FluxScrubEffect;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Checks for the faults fixed in 0.9.0.2. */
final class FaultChecks {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, VerificationChecks.ID);
    private static final Map<String, Consumer<GameTestHelper>> CHECKS = new LinkedHashMap<>();

    static {
        CHECKS.put("faults_tools", FaultChecks::tools);
        CHECKS.put("faults_drain", FaultChecks::drain);
        CHECKS.put("faults_claims", FaultChecks::claims);
        CHECKS.put("faults_experience_mobs", FaultChecks::experienceMobs);
        CHECKS.put("faults_shots", FaultChecks::shots);
        CHECKS.put("faults_crystal_in_flight", FaultChecks::crystalInFlight);
        CHECKS.put("faults_activation", FaultChecks::activation);
        CHECKS.put("faults_leggings", FaultChecks::leggings);
        CHECKS.put("faults_deconstructor", FaultChecks::deconstructor);
        CHECKS.put("faults_gun_parts", FaultChecks::gunParts);
        CHECKS.put("faults_jar_screen", FaultChecks::jarScreen);
        CHECKS.put("faults_spectator", FaultChecks::spectator);
        CHECKS.put("faults_obelisk", FaultChecks::obelisk);
        CHECKS.put("faults_pipe", FaultChecks::pipe);
        CHECKS.put("faults_fire_bowl", FaultChecks::fireBowl);
        CHECKS.forEach((name, run) -> FUNCTIONS.register(name, () -> run));
    }

    private FaultChecks() {
    }

    static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(FaultChecks::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("faults"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (String name : CHECKS.keySet()) {
            event.registerTest(id(name), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                    new TestData<>(environment, id("gun_range"), 40, 0, true)));
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VerificationChecks.ID, path);
    }

    private static Identifier tb(String path) {
        return Identifier.fromNamespaceAndPath("thaumaturgicbases", path);
    }

    /** A fake player of its own standing at {@code x, z}, in survival with empty hands. It opens block screens as a real one does. */
    private static ServerPlayer player(GameTestHelper h, String name, double x, double z) {
        ServerPlayer player = new FakePlayer(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name)) {
            @Override
            public OptionalInt openMenu(MenuProvider provider) {
                containerMenu = provider.createMenu(1, getInventory(), this);
                return OptionalInt.of(1);
            }
        };
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(x, 1.0, z));
        player.setPos(at.x, at.y, at.z);
        return player;
    }

    /** A cast by {@code caster}, with only the parts an effect reads. */
    private static CastContext cast(GameTestHelper h, LivingEntity caster) {
        return (CastContext) Proxy.newProxyInstance(FaultChecks.class.getClassLoader(), new Class<?>[] {CastContext.class}, (self, method, args) ->
                switch (method.getName()) {
                    case "level" -> h.getLevel();
                    case "caster" -> caster;
                    case "random" -> h.getLevel().getRandom();
                    case "registries" -> h.getLevel().registryAccess();
                    case "power" -> 1.0F;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    private static void apply(GameTestHelper h, AbstractEffectBehavior effect, LivingEntity caster, SpellTarget target) {
        call(AbstractEffectBehavior.class, effect, "apply", new Class<?>[] {CastContext.class, SpellTarget.class, float.class, int.class},
                cast(h, caster), target, 1.0F, 0);
    }

    private static Object call(Class<?> owner, Object self, String name, Class<?>[] types, Object... args) {
        try {
            Method method = owner.getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(self, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(owner.getSimpleName() + "." + name, e);
        }
    }

    private static SpellTarget at(BlockPos pos) {
        return SpellTarget.of(new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false), new Vec3(0, -1, 0));
    }

    /** Runs {@code run} while a land claim holds {@code pos}: breaking there is refused. */
    private static void claimed(BlockPos pos, Runnable run) {
        Consumer<BreakBlockEvent> claim = event -> {
            if (event.getPos().equals(pos)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(claim);
        try {
            run.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
    }

    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, double x, double z) {
        T mob = type.create(h.getLevel(), EntitySpawnReason.COMMAND);
        h.assertTrue(mob != null, "Could not make a " + type);
        mob.setPersistenceRequired();
        Vec3 at = h.absoluteVec(new Vec3(x, 1.0, z));
        mob.setPos(at.x, at.y, at.z);
        ChampionHelper.markRolled(mob);
        mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static int dropped(GameTestHelper h, Item item) {
        BlockPos from = h.absolutePos(BlockPos.ZERO);
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(from).inflate(1).expandTowards(24, 6, 9), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** A gun with an Aversio jar, the Executioner frame and Power. */
    private static ItemStack fittedGun(GameTestHelper h) {
        ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
        gun.set(TBRevolver.SLOT_COMPONENTS.get(TBRevolver.FRAME_SLOT).get(), new TBRevolver.Level(tb("executioner"), 1));
        gun.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(List.of(jar(h, 10), ItemStack.EMPTY, ItemStack.EMPTY)));
        return gun;
    }

    private static ItemStack jar(GameTestHelper h, int amount) {
        ItemStack jar = new ItemStack(TTItems.JAR_NORMAL.get());
        jar.set(TTDataComponents.ESSENTIA_CONTENTS.get(),
                new EssentiaList(AspectList.of(new AspectInstance(Aspects.resolve(h.getLevel(), TTAspects.AVERSIO), amount))));
        return jar;
    }

    // ---- tests ----

    /** Every block that needs a tool names one: it drops to a netherite pickaxe, and every tool tag it is in agrees. */
    private static void tools(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        List<String> bad = new ArrayList<>();
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            BlockState state = block.defaultBlockState();
            if (!id.getNamespace().equals("thaumaturgicbases") || !state.requiresCorrectToolForDrops()) continue;
            checked++;
            if (!pick.isCorrectToolForDrops(state)) bad.add(id.getPath() + " (no tool)");
            else if (Block.getDrops(state, level, pos, null, null, pick).isEmpty()) bad.add(id.getPath() + " (no drop)");
        }
        h.assertTrue(bad.isEmpty(), "Blocks that drop nothing to a netherite pickaxe: " + bad);
        h.assertTrue(checked >= 13, "Only " + checked + " blocks need a tool");
        h.succeed();
    }

    /** Liquid Drain takes the water out of a waterlogged chest and leaves the chest and its contents; a claim stops it. */
    private static void drain(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_drain", 1.5, 1.5);
        DrainEffect drain = new DrainEffect(16.0, true, 0.0F, 0.0F, 0.0F);
        BlockPos chest = h.absolutePos(new BlockPos(5, 1, 4));
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
        ((Container) level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 7));
        claimed(chest, () -> apply(h, drain, player, at(chest)));
        h.assertTrue(level.getFluidState(chest).isSource(), "A claimed chest keeps its water");
        apply(h, drain, player, at(chest));
        h.assertTrue(level.getBlockState(chest).is(Blocks.CHEST), "The drained chest stays, found " + level.getBlockState(chest));
        h.assertTrue(level.getFluidState(chest).isEmpty(), "The drained chest is dry");
        h.assertTrue(((Container) level.getBlockEntity(chest)).getItem(0).getCount() == 7, "The drained chest keeps its contents");
        for (Block liquid : List.of(Blocks.WATER, Blocks.LAVA)) {
            BlockPos pool = h.absolutePos(new BlockPos(9, 1, 4));
            level.setBlock(pool, liquid.defaultBlockState(), 2);
            claimed(pool, () -> apply(h, drain, player, at(pool)));
            h.assertTrue(level.getBlockState(pool).is(liquid), "A claimed pool of " + liquid + " stays");
            apply(h, drain, player, at(pool));
            h.assertTrue(level.getBlockState(pool).isAir(), "A pool of " + liquid + " is drained");
        }
        level.removeBlock(chest, false);
        h.succeed();
    }

    /** Flux Scrubbing and Experience leave a claimed block alone and work beside it. */
    private static void claims(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_claims", 1.5, 1.5);
        BlockPos stone = h.absolutePos(new BlockPos(5, 1, 4));
        ExperienceEffect experience = new ExperienceEffect(16.0, 0.0F, 0.0F, 1, false, 0.0F);
        level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        claimed(stone, () -> apply(h, experience, player, at(stone)));
        h.assertTrue(level.getBlockState(stone).is(Blocks.STONE), "Experience leaves a claimed block");
        apply(h, experience, player, at(stone));
        h.assertTrue(level.getBlockState(stone).isAir(), "Experience takes an unclaimed block");
        BlockPos flux = h.absolutePos(new BlockPos(9, 1, 4));
        FluxScrubEffect scrub = new FluxScrubEffect(16.0, 0, 1, 0, 0.0F, 0, 0.0F);
        level.setBlock(flux, TTBlocks.FLUX_GOO.get().defaultBlockState(), 2);
        claimed(flux, () -> apply(h, scrub, player, at(flux)));
        h.assertTrue(level.getBlockState(flux).is(TTBlocks.FLUX_GOO.get()), "Flux Scrubbing leaves claimed flux");
        apply(h, scrub, player, at(flux));
        h.assertTrue(level.getBlockState(flux).isAir(), "Flux Scrubbing takes unclaimed flux");
        h.succeed();
    }

    /** The mob upgrade of Experience spares armor stands, pets and pack animals, and drops the gear of what it takes. */
    private static void experienceMobs(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_xp", 1.5, 1.5);
        ExperienceEffect experience = new ExperienceEffect(16.0, 0.0F, 0.0F, 1, true, 0.0F);
        ArmorStand stand = EntityType.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
        Vec3 at = h.absoluteVec(new Vec3(5.5, 1.0, 2.5));
        stand.setPos(at.x, at.y, at.z);
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        level.addFreshEntity(stand);
        Wolf pet = mob(h, EntityType.WOLF, 8.5, 2.5);
        pet.setTame(true, false);
        Donkey pack = mob(h, EntityType.DONKEY, 11.5, 2.5);
        pack.setTamed(true);
        Husk armed = mob(h, EntityType.HUSK, 5.5, 6.5);
        for (EquipmentSlot slot : EquipmentSlot.values()) armed.setItemSlot(slot, ItemStack.EMPTY);
        armed.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        armed.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        Pig saddled = mob(h, EntityType.PIG, 8.5, 6.5);
        saddled.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        saddled.setGuaranteedDrop(EquipmentSlot.SADDLE);
        for (LivingEntity e : List.of(stand, pet, pack, armed, saddled)) {
            apply(h, experience, player, SpellTarget.entity(e, new Vec3(1, 0, 0)));
        }
        h.assertTrue(!stand.isRemoved() && stand.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET), "The armor stand stays with its helmet");
        h.assertTrue(!pet.isRemoved(), "The pet stays");
        h.assertTrue(!pack.isRemoved(), "The pack animal stays");
        h.assertTrue(armed.isRemoved() && saddled.isRemoved(), "Wild creatures are taken");
        h.assertTrue(dropped(h, Items.DIAMOND_SWORD) == 1, "The husk's picked up sword drops");
        h.assertTrue(dropped(h, Items.SADDLE) == 1, "The pig's saddle drops");
        for (Entity e : List.of(stand, pet, pack)) e.discard();
        h.succeed();
    }

    /** A shot hurts the part of the Ender Dragon it hits for the frame's damage, breaks an end crystal and spares a boat. */
    private static void shots(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_shots", 1.5, 1.5);
        ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level, EntitySpawnReason.COMMAND);
        ChampionHelper.markRolled(dragon);
        Vec3 at = h.absoluteVec(new Vec3(12.0, 2.0, 4.0));
        dragon.setPos(at.x, at.y, at.z);
        float before = dragon.getHealth();
        RevolverBullet first = strike(level, player, gun, dragon.head);
        float damage = RevolverItem.frame(gun, level.registryAccess()).damage();
        h.assertTrue(Math.abs(before - dragon.getHealth() - damage) < 0.01F, "The dragon's head loses " + damage + ", lost " + (before - dragon.getHealth()));
        h.assertTrue(first.isRemoved(), "The shot ends in the dragon");

        EndCrystal crystal = new EndCrystal(level, at.x, at.y, at.z);
        Consumer<ExplosionEvent.Start> calm = event -> {
            if (event.getExplosion().getDirectSourceEntity() == crystal) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(calm);
        RevolverBullet second = null;
        try {
            level.addFreshEntity(crystal);
            second = strike(level, player, gun, crystal);
        } finally {
            NeoForge.EVENT_BUS.unregister(calm);
        }
        h.assertTrue(crystal.isRemoved(), "The end crystal breaks");
        h.assertTrue(second.isRemoved(), "The shot ends in the crystal");

        var boat = EntityType.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
        boat.setPos(at.x, at.y, at.z);
        RevolverBullet third = strike(level, player, gun, boat);
        h.assertTrue(!third.isRemoved() && !boat.isRemoved(), "The shot flies on past a boat");
        third.discard();
        h.succeed();
    }

    /** A real shot down the range finds the crystal in its way. */
    private static void crystalInFlight(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_flight", 1.5, 4.5);
        Vec3 at = h.absoluteVec(new Vec3(8.5, 1.0, 4.5));
        EndCrystal crystal = new EndCrystal(level, at.x, at.y, at.z);
        Consumer<ExplosionEvent.Start> calm = event -> {
            if (event.getExplosion().getDirectSourceEntity() == crystal) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(calm);
        level.addFreshEntity(crystal);
        Vec3 from = h.absoluteVec(new Vec3(2.5, 2.0, 4.5));
        var bullet = new RevolverBullet(level, player, new ItemStack(TBRevolver.REVOLVER.get()), from, new Vec3(1, 0, 0), false, -1);
        level.addFreshEntity(bullet);
        h.succeedWhen(() -> {
            h.assertTrue(crystal.isRemoved(), "The shot reaches the end crystal");
            NeoForge.EVENT_BUS.unregister(calm);
        });
    }

    private static RevolverBullet strike(ServerLevel level, Player shooter, ItemStack gun, Entity struck) {
        var bullet = new RevolverBullet(level, shooter, gun, struck.position().subtract(1, 0, 0), new Vec3(1, 0, 0), false, -1);
        call(RevolverBullet.class, bullet, "onHitEntity", new Class<?>[] {EntityHitResult.class}, new EntityHitResult(struck));
        return bullet;
    }

    /** The Activation focus: a far chest opens and stays open in range, closes out of range, and a refused click opens nothing. */
    private static void activation(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_activation", 1.5, 4.5);
        BlockPos chest = h.absolutePos(new BlockPos(22, 1, 4));
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ItemStack caster = new ItemStack(BuiltInRegistries.ITEM.stream().filter(i -> i instanceof ICaster).findFirst().orElseThrow());
        caster.set(TBComponents.ACTIVATION_LINK.get(), GlobalPos.of(level.dimension(), chest));
        player.setItemInHand(InteractionHand.MAIN_HAND, caster);
        ActivationEffect effect = new ActivationEffect(16.0, 32);
        Consumer<PlayerInteractEvent.RightClickBlock> claim = event -> {
            if (event.getPos().equals(chest)) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(claim);
        try {
            apply(h, effect, player, SpellTarget.origin(player));
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        h.assertTrue(player.containerMenu == player.inventoryMenu, "A refused click opens nothing");
        apply(h, effect, player, SpellTarget.origin(player));
        AbstractContainerMenu menu = player.containerMenu;
        h.assertTrue(menu != player.inventoryMenu, "The far chest opens");
        h.assertTrue(menu.stillValid(player), "The far chest stays open");
        player.containerMenu = player.inventoryMenu;
        h.assertTrue(!menu.stillValid(player), "Only the open screen reaches that far");
        apply(h, effect, player, SpellTarget.origin(player));
        menu = player.containerMenu;
        Vec3 away = player.position().subtract(40, 0, 0);
        player.setPos(away.x, away.y, away.z);
        h.assertTrue(!menu.stillValid(player), "The chest closes out of the spell's range");
        player.containerMenu = player.inventoryMenu;
        level.removeBlock(chest, false);
        h.succeed();
    }

    /** The Bloody Leggings give a player half knockback resistance. */
    private static void leggings(GameTestHelper h) {
        ServerPlayer player = player(h, "faults_leggings", 1.5, 1.5);
        new ItemStack(TBBloodyMess.BLOODY_LEGS.get()).forEachModifier(EquipmentSlot.LEGS, (attribute, modifier) -> {
            if (attribute.is(Attributes.KNOCKBACK_RESISTANCE)) player.getAttribute(attribute).addOrUpdateTransientModifier(modifier);
        });
        double value = player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        h.assertTrue(Math.abs(value - 0.5) < 1.0E-6, "Knockback resistance is 0.5, is " + value);
        h.succeed();
    }

    /** A broken Entity Deconstructor drops the crystal blocks fitted to it, once. */
    private static void deconstructor(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(5, 1, 4));
        level.setBlockAndUpdate(pos, TBDevices.ENTITY_DECONSTRUCTOR.get().defaultBlockState());
        List<Item> crystals = TBRegistry.CRYSTALS.subList(0, 6).stream().map(c -> TBRegistry.CRYSTAL_BLOCKS.get(c).asItem()).toList();
        var be = (DeconstructorBlockEntity) level.getBlockEntity(pos);
        for (Item crystal : crystals.subList(0, 4)) {
            h.assertTrue((boolean) call(DeconstructorBlockEntity.class, be, "addCrystal", new Class<?>[] {ItemStack.class}, new ItemStack(crystal)), "It takes " + crystal);
        }
        for (Item crystal : crystals) h.assertTrue(dropped(h, crystal) == 0, "Fitting a crystal drops nothing");
        level.destroyBlock(pos, false);
        for (int i = 0; i < 6; i++) h.assertTrue(dropped(h, crystals.get(i)) == (i < 4 ? 1 : 0), "Crystal " + i + " dropped " + dropped(h, crystals.get(i)));
        h.succeed();
    }

    /** A gun that breaks gives back its jar and frame; a fitted gun is never used up to repair another. */
    private static void gunParts(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_gun", 1.5, 1.5);
        ItemStack gun = fittedGun(h);
        gun.setDamageValue(gun.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        gun.getItem().postHurtEnemy(gun, player, player);
        h.assertTrue(player.getMainHandItem().isEmpty() || !player.getMainHandItem().is(TBRevolver.REVOLVER.get()), "The worn out gun breaks");
        h.assertTrue(player.getInventory().contains(new ItemStack(BuiltInRegistries.ITEM.getOptional(tb("revolver_frame_executioner")).orElseThrow())), "The frame comes back");
        h.assertTrue(player.getInventory().contains(jar(h, 10)), "The jar comes back with its essentia");

        ItemStack plain = new ItemStack(TBRevolver.REVOLVER.get());
        plain.setDamageValue(50);
        ItemStack fitted = fittedGun(h);
        fitted.setDamageValue(50);
        h.assertTrue(plain.isCombineRepairable() && !fitted.isCombineRepairable(), "Only a plain gun repairs another in the grid");
        var access = ContainerLevelAccess.create(level, h.absolutePos(new BlockPos(1, 1, 1)));
        for (ItemStack other : List.of(plain, fitted)) {
            boolean works = other == plain;
            GrindstoneMenu stone = new GrindstoneMenu(1, player.getInventory(), access);
            stone.getSlot(0).set(plain.copy());
            stone.getSlot(1).set(other.copy());
            h.assertTrue(stone.getSlot(2).hasItem() == works, "Grindstone, " + (works ? "plain" : "fitted") + " gun");
            AnvilMenu anvil = new AnvilMenu(1, player.getInventory(), access);
            anvil.getSlot(0).set(plain.copy());
            anvil.getSlot(1).set(other.copy());
            h.assertTrue(anvil.getSlot(2).hasItem() == works, "Anvil, " + (works ? "plain" : "fitted") + " gun as the material");
        }
        h.succeed();
    }

    /** A gun whose jar changes while its jar screen is open shows the change, so no essentia comes back. */
    private static void jarScreen(GameTestHelper h) {
        ServerPlayer player = player(h, "faults_jars", 1.5, 1.5);
        ItemStack gun = fittedGun(h);
        player.getInventory().setItem(0, gun);
        AmmoJarMenu menu = new AmmoJarMenu(1, player.getInventory(), 0);
        h.assertTrue(ItemStack.matches(menu.getSlot(0).getItem(), jar(h, 10)), "The screen shows the jar");
        gun.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(List.of(jar(h, 4), ItemStack.EMPTY, ItemStack.EMPTY)));
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        h.assertTrue(ItemStack.matches(menu.getCarried(), jar(h, 4)), "The jar picked up holds what the gun left in it");
        h.assertTrue(RevolverItem.jars(gun).stream().allMatch(ItemStack::isEmpty), "The gun has no jar left");
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        h.assertTrue(ItemStack.matches(RevolverItem.jars(gun).get(0), jar(h, 4)), "The jar goes back in");
        gun.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(List.of(jar(h, 2), ItemStack.EMPTY, ItemStack.EMPTY)));
        menu.broadcastChanges();
        h.assertTrue(ItemStack.matches(menu.getSlot(0).getItem(), jar(h, 2)), "The open screen follows the gun");
        h.succeed();
    }

    /** A spectator fires no shot; the same gun fires for a player. */
    private static void spectator(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_spectator", 1.5, 4.5);
        ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
        gun.set(TBRevolver.SHOTS.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
        RevolverItem.fire(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == 2, "A spectator spends no shot");
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        RevolverItem.fire(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == 1, "A player does");
        h.succeed();
    }

    /** The Crying Obelisk never wakes a player on magma or in lava or fire. */
    private static void obelisk(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(5, 2, 4));
        BlockState obelisk = BuiltInRegistries.BLOCK.getOptional(tb("crying_obsidian")).orElseThrow().defaultBlockState();
        level.setBlock(base, obelisk, 2);
        level.setBlock(base.above(), obelisk, 2);
        // The four spots in the order the obelisk looks at them.
        BlockPos spot = base.offset(-2, -1, -2);
        level.setBlock(spot, Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
        for (int i = 1; i < 4; i++) level.setBlock(spot.south(i), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(spot.south(1).above(), Blocks.LAVA.defaultBlockState(), 2);
        level.setBlock(spot.south(2).above(), Blocks.FIRE.defaultBlockState(), 2);
        var wake = obelisk.getBlock().getRespawnPosition(obelisk, EntityType.PLAYER, level, base, 0.0F);
        h.assertTrue(wake.isPresent() && BlockPos.containing(wake.get().position()).equals(spot.south(3).above()),
                "The player wakes on the safe spot, not " + wake.map(w -> h.relativePos(BlockPos.containing(w.position())).toShortString()).orElse("nowhere"));
        for (int i = 0; i < 4; i++) {
            level.setBlock(spot.south(i).above(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(spot.south(i), Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(base.above(), Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(base, Blocks.AIR.defaultBlockState(), 2);
        h.succeed();
    }

    /** Smoking a pipe uses up tobacco in survival and none in creative. */
    private static void pipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = player(h, "faults_pipe", 1.5, 1.5);
        ItemStack pipe = new ItemStack(BuiltInRegistries.ITEM.stream().filter(i -> i instanceof SmokingPipeItem).findFirst().orElseThrow());
        player.setItemInHand(InteractionHand.MAIN_HAND, pipe);
        player.getInventory().setItem(5, new ItemStack(TBTobacco.TOBACCO.values().iterator().next().get(), 5));
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        pipe.getItem().finishUsingItem(pipe, level, player);
        h.assertTrue(player.getInventory().getItem(5).getCount() == 5, "Creative keeps its tobacco");
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        pipe.getItem().finishUsingItem(pipe, level, player);
        h.assertTrue(player.getInventory().getItem(5).getCount() == 4, "Survival uses one tobacco");
        h.succeed();
    }

    /** A scared creature looks for a way out once a second at most, and its fear ends by the clock. */
    private static void fireBowl(GameTestHelper h) {
        Husk husk = mob(h, EntityType.HUSK, 5.5, 4.5);
        // A husk is in the fears_fire tag, so it got the goal when it joined the level.
        AvoidFireBowlGoal goal = husk.goalSelector.getAvailableGoals().stream().map(w -> w.getGoal())
                .filter(AvoidFireBowlGoal.class::isInstance).map(AvoidFireBowlGoal.class::cast).findFirst().orElse(null);
        h.assertTrue(goal != null, "The husk has no fire bowl goal");
        AvoidFireBowlGoal.scare(husk, h.absolutePos(new BlockPos(1, 1, 1)));
        long now = h.getLevel().getGameTime();
        goal.canUse();
        h.assertTrue(field(goal, "nextLook") > now, "The next look waits");
        h.assertTrue(!goal.canUse(), "No second look in the same tick");
        h.assertTrue(field(goal, "scaredUntil") == now + 100, "The fear has an end");
        husk.discard();
        h.succeed();
    }

    private static long field(Object owner, String name) {
        try {
            var field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.getLong(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name, e);
        }
    }
}
