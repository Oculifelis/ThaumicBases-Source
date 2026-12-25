package com.oculifelis.checks.thaumaturgicbases;

import com.leclowndu93150.thaumaturge.api.aspect.AspectDataMaps;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import com.thaumaturgicbases.block.OverchanterBlockEntity;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.nodes.NodeType;
import com.leclowndu93150.thaumaturge.content.aura.node.BlockEntityNode;
import com.leclowndu93150.thaumaturge.content.aura.node.NodeData;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.thaumaturgicbases.node.NodeFocusItem;
import com.thaumaturgicbases.node.NodeManipulatorBlockEntity;
import com.thaumaturgicbases.node.TBNodes;
import java.util.Optional;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.Direction;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.BlockHitResult;
import com.thaumaturgicbases.TBDevices;
import com.thaumaturgicbases.TBTobacco;
import com.thaumaturgicbases.block.AdvancedFurnaceBlockEntity;
import com.thaumaturgicbases.menu.TBAnvilMenu;
import com.thaumaturgicbases.revolver.AmmoJarMenu;
import com.thaumaturgicbases.revolver.TBRevolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.transfer.item.ItemResource;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/** Development checks loaded from the verification source set, separate from the ordinary mod jar. */
@Mod(VerificationChecks.ID)
public final class VerificationChecks {
    public static final String ID = "thaumaturgicbases_checks";
    private static final String TARGET = "thaumaturgicbases";
    static final Logger LOG = LogUtils.getLogger();
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, ID);
    private static final List<String> TESTS = List.of("registered_items_have_names_and_models", "recipe_resources_load", "pack_crops", "machine_regressions", "node_refund", "overchanter_budget", "gun_cooldown_per_gun", "gun_fire_button");
    static {
        FUNCTIONS.register(TESTS.get(0), () -> VerificationChecks::items);
        FUNCTIONS.register(TESTS.get(1), () -> VerificationChecks::recipes);
        FUNCTIONS.register("overchanter_budget", () -> VerificationChecks::overchanter_budget);
        FUNCTIONS.register("node_refund", () -> VerificationChecks::node_refund);
        FUNCTIONS.register("gun_cooldown_per_gun", () -> VerificationChecks::gunCooldownPerGun);
        FUNCTIONS.register("gun_fire_button", () -> VerificationChecks::gunFireButton);
        FUNCTIONS.register("machine_regressions", () -> VerificationChecks::machine_regressions);
        FUNCTIONS.register("pack_crops", () -> VerificationChecks::cropRules);
    }

    public VerificationChecks(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(VerificationChecks::registerTests);
        GunSetChecks.register(bus);
        IaaChecks.register(bus);
        GroupChecks.register(bus);
        FaultChecks.register(bus);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (String name : TESTS) {
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(name));
            event.registerTest(id(name), new FunctionGameTestInstance(function, new TestData<>(environment, id("arena"), 40, 0, true)));
        }
    }

    public static void machine_regressions(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var inventory = player.getInventory();

        ItemStack mortar = new ItemStack(TBTobacco.MORTAR.get());
        var name = Component.literal("Named mortar");
        mortar.set(DataComponents.CUSTOM_NAME, name);
        ItemStack remainder = mortar.getCraftingRemainder().create();
        h.assertTrue(name.equals(remainder.get(DataComponents.CUSTOM_NAME)) && remainder.getDamageValue() == 1,
                "Crafting keeps the mortar name and spends one durability");

        ItemStack previous = inventory.getItem(0);
        try {
            ItemStack original = new ItemStack(TBRevolver.REVOLVER.get());
            inventory.setItem(0, original);
            var menu = new AmmoJarMenu(1, inventory, 0);
            h.assertTrue(menu.stillValid(player), "Ammo menu accepts the original stack");
            inventory.setItem(0, original.copy());
            h.assertTrue(!menu.stillValid(player), "Replacing the gun closes its ammo menu");
        } finally {
            inventory.setItem(0, previous);
        }

        var anvil = new TBAnvilMenu(2, inventory, ContainerLevelAccess.NULL, TBDevices.THAUMIC_ANVIL.get());
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        tool.setDamageValue(100);
        tool.set(DataComponents.REPAIR_COST, 39);
        anvil.getSlot(0).set(tool);
        anvil.getSlot(1).set(new ItemStack(Items.IRON_INGOT));
        h.assertTrue(anvil.getCost() == 40 && anvil.getSlot(2).hasItem(), "Thaumic anvil permits a 40-level repair");
        var enchanted = new ItemStack(Items.DIAMOND_SWORD);
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        enchanted.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 5);
        enchanted.enchant(enchantments.getOrThrow(Enchantments.LOOTING), 3);
        enchanted.enchant(enchantments.getOrThrow(Enchantments.FIRE_ASPECT), 2);
        enchanted.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 3);
        enchanted.enchant(enchantments.getOrThrow(Enchantments.KNOCKBACK), 2);
        enchanted.enchant(enchantments.getOrThrow(Enchantments.SWEEPING_EDGE), 3);
        anvil.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
        anvil.getSlot(1).set(enchanted);
        h.assertTrue(anvil.getCost() >= 40 && anvil.getCost() < 60 && anvil.getSlot(2).hasItem(),
                "Thaumic anvil accepts expensive enchantments with zero prior work");
        anvil.getSlot(1).set(new ItemStack(Items.IRON_INGOT));
        var expensive = tool.copy();
        expensive.set(DataComponents.REPAIR_COST, 59);
        anvil.getSlot(0).set(expensive);
        h.assertTrue(anvil.getCost() == 60 && !anvil.getSlot(2).hasItem(), "Thaumic anvil refuses a 60-level repair");
        var voidAnvil = new TBAnvilMenu(3, inventory, ContainerLevelAccess.NULL, TBDevices.VOID_ANVIL.get());
        voidAnvil.getSlot(0).set(expensive.copy());
        voidAnvil.getSlot(1).set(new ItemStack(Items.IRON_INGOT));
        h.assertTrue(voidAnvil.getCost() == 3 && voidAnvil.getSlot(2).hasItem(), "Void anvil charges three levels");

        var hand = InteractionHand.MAIN_HAND;
        var held = player.getItemInHand(hand);
        var bowl = new BlockPos(2, 2, 3);
        var bowlPos = h.absolutePos(bowl);
        h.setBlock(bowl, TBDevices.CAMPFIRE.get());
        var hit = new BlockHitResult(bowlPos.getCenter(), Direction.UP, bowlPos, false);
        try {
            player.setItemInHand(hand, new ItemStack(Items.OAK_LOG));
            level.getBlockState(bowlPos).useItemOn(player.getItemInHand(hand), level, player, hand, hit);
            player.setItemInHand(hand, new ItemStack(Items.LAVA_BUCKET));
            level.getBlockState(bowlPos).useItemOn(player.getItemInHand(hand), level, player, hand, hit);
            h.assertTrue(player.getItemInHand(hand).is(Items.BUCKET), "Campfire returns the spent lava bucket");
        } finally {
            player.setItemInHand(hand, held);
        }

        var local = new BlockPos(2, 2, 2);
        var pos = h.absolutePos(local);
        var block = TBDevices.ADVANCED_FURNACE.get();
        h.setBlock(local, block);
        var furnace = (AdvancedFurnaceBlockEntity) level.getBlockEntity(pos);
        int baseInterval = furnace.ventInterval();
        furnace.itemSlots().set(0, ItemResource.of(Items.COAL), 1);
        furnace.itemSlots().set(1, ItemResource.of(TTItems.ALUMENTUM.get()), 1);
        furnace.fuelRemaining = 1;
        var ticker = block.getTicker(level, level.getBlockState(pos), TBDevices.ADVANCED_FURNACE_BE.get());
        ticker.tick(level, pos, level.getBlockState(pos), furnace);
        h.assertTrue(furnace.fuelRemaining > 1 && furnace.ventInterval() == Math.max(1, baseInterval / 2),
                "Alumentum receives its boost on a continuous refuel");
        h.succeed();
    }


    /**
     * Two revolvers, one in each hand, through the same path a right-click takes: firing one starts its own delay and
     * leaves the other free to fire; the first fires again once its delay is over.
     */
    public static void gunCooldownPerGun(GameTestHelper h) {
        var level = h.getLevel();
        var player = gunner(h, "checks_cooldown");
        ItemStack mainBefore = player.getMainHandItem(), offBefore = player.getOffhandItem();
        ItemStack main = new ItemStack(TBRevolver.REVOLVER.get()), off = new ItemStack(TBRevolver.REVOLVER.get());
        main.set(TBRevolver.SHOTS.get(), 3);
        off.set(TBRevolver.SHOTS.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, main);
        player.setItemInHand(InteractionHand.OFF_HAND, off);
        player.setShiftKeyDown(false);
        int delay = com.thaumaturgicbases.revolver.RevolverItem.frame(main, level.registryAccess()).delay();
        java.util.function.ToIntFunction<InteractionHand> pull = hand -> {
            player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
            return player.getItemInHand(hand).getOrDefault(TBRevolver.SHOTS.get(), 0);
        };
        Runnable restore = () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, mainBefore);
            player.setItemInHand(InteractionHand.OFF_HAND, offBefore);
            level.getEntitiesOfClass(com.thaumaturgicbases.revolver.RevolverBullet.class, player.getBoundingBox().inflate(64), b -> b.getOwner() == player).forEach(e -> e.discard());
        };
        try {
            h.assertTrue(delay > 2, "The standard frame has a delay between shots");
            h.assertTrue(pull.applyAsInt(InteractionHand.MAIN_HAND) == 2, "The main-hand revolver fires");
            h.assertTrue(pull.applyAsInt(InteractionHand.MAIN_HAND) == 2, "The main-hand revolver waits out its delay");
            h.assertTrue(pull.applyAsInt(InteractionHand.OFF_HAND) == 2, "The off-hand revolver still fires while the other cools down");
            h.assertTrue(pull.applyAsInt(InteractionHand.OFF_HAND) == 2, "The off-hand revolver then waits out its own delay");
        } catch (RuntimeException e) {
            restore.run();
            throw e;
        }
        h.runAfterDelay(delay + 1, () -> {
            try {
                h.assertTrue(pull.applyAsInt(InteractionHand.MAIN_HAND) == 1, "The main-hand revolver fires again after its delay");
            } finally {
                restore.run();
            }
            h.succeed();
        });
    }

    /** A fake player of the test's own, standing in its arena and aiming straight up, so its shots touch no other test. */
    private static net.minecraft.server.level.ServerPlayer gunner(GameTestHelper h, String name) {
        var player = FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(
                java.util.UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name));
        var at = h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5));
        player.snapTo(at.x, at.y, at.z, 0.0F, -90.0F);
        return player;
    }

    /** The fire button: with LEFT the use key no longer fires a main-hand gun and the attack key does; RIGHT is unchanged. */
    public static void gunFireButton(GameTestHelper h) {
        var level = h.getLevel();
        var player = gunner(h, "checks_fire_button");
        ItemStack mainBefore = player.getMainHandItem(), offBefore = player.getOffhandItem();
        java.util.function.Supplier<ItemStack> loaded = () -> {
            ItemStack gun = new ItemStack(TBRevolver.REVOLVER.get());
            gun.set(TBRevolver.SHOTS.get(), 3);
            return gun;
        };
        java.util.function.ToIntFunction<InteractionHand> shots = hand -> player.getItemInHand(hand).getOrDefault(TBRevolver.SHOTS.get(), 0);
        java.util.function.Consumer<InteractionHand> use = hand -> player.gameMode.useItem(player, level, player.getItemInHand(hand), hand);
        try {
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, loaded.get());
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            h.assertTrue(!com.thaumaturgicbases.revolver.GunButtons.left(player), "A player the server has not heard from fires with the use key");
            use.accept(InteractionHand.MAIN_HAND);
            h.assertTrue(shots.applyAsInt(InteractionHand.MAIN_HAND) == 2, "Fire button RIGHT: the use key fires");

            com.thaumaturgicbases.revolver.GunButtons.setLeft(player, true);
            player.setItemInHand(InteractionHand.MAIN_HAND, loaded.get());
            player.setItemInHand(InteractionHand.OFF_HAND, loaded.get());
            use.accept(InteractionHand.MAIN_HAND);
            use.accept(InteractionHand.OFF_HAND);
            h.assertTrue(shots.applyAsInt(InteractionHand.MAIN_HAND) == 3 && shots.applyAsInt(InteractionHand.OFF_HAND) == 3,
                    "Fire button LEFT: the use key fires neither gun");
            h.assertTrue(com.thaumaturgicbases.revolver.GunButtons.attackHand(player) == InteractionHand.MAIN_HAND, "The attack key aims at the main-hand gun");
            h.assertTrue(com.thaumaturgicbases.revolver.GunButtons.attackFire(player, InteractionHand.MAIN_HAND).consumesAction()
                    && shots.applyAsInt(InteractionHand.MAIN_HAND) == 2, "The attack key fires the main-hand gun");
            h.assertTrue(com.thaumaturgicbases.revolver.GunButtons.attackHand(player) == InteractionHand.OFF_HAND,
                    "While the main gun cools down the attack key aims at the off-hand gun");
            h.assertTrue(com.thaumaturgicbases.revolver.GunButtons.attackFire(player, InteractionHand.OFF_HAND).consumesAction()
                    && shots.applyAsInt(InteractionHand.OFF_HAND) == 2, "The attack key fires the off-hand gun");
            h.assertTrue(com.thaumaturgicbases.revolver.GunButtons.attackHand(player) == InteractionHand.MAIN_HAND
                    && !com.thaumaturgicbases.revolver.GunButtons.attackFire(player, InteractionHand.MAIN_HAND).consumesAction()
                    && shots.applyAsInt(InteractionHand.MAIN_HAND) == 2, "With both guns cooling the attack key still never swings and fires nothing");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.setItemInHand(InteractionHand.OFF_HAND, loaded.get());
            h.assertTrue(com.thaumaturgicbases.revolver.GunButtons.attackHand(player) == null, "A sword in the main hand still attacks");
            use.accept(InteractionHand.OFF_HAND);
            h.assertTrue(shots.applyAsInt(InteractionHand.OFF_HAND) == 2, "Next to a sword the off-hand gun fires with the use key");

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, loaded.get());
            h.assertTrue(com.thaumaturgicbases.revolver.GunButtons.attackHand(player) == InteractionHand.OFF_HAND, "An empty main hand lets the attack key fire the off-hand gun");
            use.accept(InteractionHand.OFF_HAND);
            h.assertTrue(shots.applyAsInt(InteractionHand.OFF_HAND) == 3, "...and then the use key does not fire it");
            h.assertTrue(com.thaumaturgicbases.revolver.GunButtons.attackFire(player, InteractionHand.OFF_HAND).consumesAction()
                    && shots.applyAsInt(InteractionHand.OFF_HAND) == 2, "The attack key fires the off-hand gun");
        } finally {
            com.thaumaturgicbases.revolver.GunButtons.setLeft(player, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, mainBefore);
            player.setItemInHand(InteractionHand.OFF_HAND, offBefore);
            level.getEntitiesOfClass(com.thaumaturgicbases.revolver.RevolverBullet.class, player.getBoundingBox().inflate(64), b -> b.getOwner() == player).forEach(e -> e.discard());
        }
        h.succeed();
    }

    public static void node_refund(GameTestHelper h) {
        var level = h.getLevel();
        var local = new BlockPos(2, 3, 2);
        var pos = h.absolutePos(local);
        h.setBlock(local.below(), TTBlocks.NODE.get());
        h.setBlock(local, TBNodes.NODE_MANIPULATOR.get());
        var manipulator = (NodeManipulatorBlockEntity) level.getBlockEntity(pos);
        var node = (BlockEntityNode) level.getBlockEntity(pos.below());
        var aspect = Aspects.resolve(level, TTAspects.AER);
        var pool = AspectList.EMPTY.add(aspect, 4);
        var player = FakePlayerFactory.getMinecraft(level);
        var focus = NodeFocusItem.of(TBNodes.NODE_FOCUS.get(), id("guaranteed_refund"));
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        level.getBlockState(pos).useItemOn(focus, level, player, InteractionHand.MAIN_HAND, hit);
        h.succeedWhen(() -> {
            h.assertTrue(level.getGameTime() % 2 == 0, "Wait for a manipulator work tick");
            node.applyNodeData(new NodeData(NodeType.NORMAL, Optional.empty(), pool, pool));
            NodeManipulatorBlockEntity.serverTick(level, pos, level.getBlockState(pos), manipulator);
            h.assertTrue(node.drain(aspect, 4), "Drain the last four points");
            NodeManipulatorBlockEntity.serverTick(level, pos, level.getBlockState(pos), manipulator);
            h.assertTrue(node.amountOf(aspect) == 4, "Efficiency restores an aspect drained to zero");
        });
    }

    public static void overchanter_budget(GameTestHelper h) {
        var level = h.getLevel();
        var loc = new BlockPos(2, 2, 2);
        var pos = h.absolutePos(loc);
        h.setBlock(loc, TBDevices.OVERCHANTER.get());
        h.setBlock(loc.east(), TTBlocks.JAR_NORMAL.get());
        h.setBlock(loc.west(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
        var aspect = Aspects.resolve(level, TTAspects.PRAECANTATIO);
        var jar = (IAspectContainer) level.getBlockEntity(h.absolutePos(loc.east()));
        h.assertTrue(jar.fill(aspect, 40) == 0, "Stock the warded jar with 40 Praecantatio");
        var be = (OverchanterBlockEntity) level.getBlockEntity(pos);
        var tool = new ItemStack(Items.IRON_PICKAXE);
        var efficiency = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
        tool.enchant(efficiency, 1);
        be.setItem(0, tool);
        for (int tick = 0; tick < 720; ++tick) {
            OverchanterBlockEntity.serverTick(level, pos, level.getBlockState(pos), be);
        }
        h.assertTrue(jar.amountOf(aspect) == 8, "An Overchanter waiting for XP spends exactly 32 Praecantatio");
        h.assertTrue(tool.getOrDefault(DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY)
                .getLevel(efficiency) == 1, "Outstanding XP still prevents completion");
        h.succeed();
    }

    private static void cropRules(GameTestHelper h) {
        boolean override = "override".equals(System.getProperty(TARGET + ".packRules"));
        var crop = com.thaumaturgicbases.TBFlora.LUCRITE.get();
        var loc = new net.minecraft.core.BlockPos(2, 3, 2);
        h.setBlock(loc.below(2), net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(loc.below(), net.minecraft.world.level.block.Blocks.FARMLAND);
        h.assertTrue(crop.defaultBlockState().canSurvive(h.getLevel(), h.absolutePos(loc)) == override, "Lucrite bedding");
        h.setBlock(loc.below(2), com.thaumaturgicbases.TBRegistry.SALIS_MUNDUS_BLOCK.get());
        h.setBlock(loc, crop.getStateForAge(crop.getMaxAge()));
        var abs = h.absolutePos(loc);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        var hit = new net.minecraft.world.phys.BlockHitResult(abs.getCenter(), net.minecraft.core.Direction.UP, abs, false);
        crop.getStateForAge(crop.getMaxAge()).useWithoutItem(h.getLevel(), player, hit);
        h.assertTrue(crop.getAge(h.getBlockState(loc)) == (override ? crop.getMaxAge() : 0), "right-click harvesting");

        var cropPos = h.absolutePos(new net.minecraft.core.BlockPos(3, 3, 3));
        var shroom = com.thaumaturgicbases.TBFlora.ASHROOM.get();
        var area = new net.minecraft.world.phys.AABB(cropPos).inflate(0.25);
        var level = h.getLevel();
        shroom.getStateForAge(0).spawnAfterBreak(level, cropPos, net.minecraft.world.item.ItemStack.EMPTY, true);
        h.assertTrue(level.getEntitiesOfClass(com.leclowndu93150.thaumaturge.content.wands.EntityAspectOrb.class, area).isEmpty(), "unripe ashroom");
        shroom.getStateForAge(shroom.getMaxAge()).spawnAfterBreak(level, cropPos, net.minecraft.world.item.ItemStack.EMPTY, true);
        var orbs = level.getEntitiesOfClass(com.leclowndu93150.thaumaturge.content.wands.EntityAspectOrb.class, area);
        var types = override ? java.util.Set.of("metallum") : java.util.Set.of("aer", "terra", "ignis", "aqua", "ordo", "perditio");
        h.assertTrue(override ? orbs.size() == 2 : orbs.size() >= 8 && orbs.size() <= 20, "ripe orb count");
        h.assertTrue(orbs.stream().noneMatch(orb -> !types.contains(orb.getAspect().identifier().getPath())), "ripe orb aspects");
        h.succeed();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static final List<String> COMPAT_PACKS = List.of("casters_gauntlet_compat", "fieldframe_compat", "primalartifice_compat", "taintedmagic_compat", "thaumictinkerer_compat");

    private static JsonObject itemModel(String item) {
        for (String pack : COMPAT_PACKS) {
            JsonObject found = packAsset(pack, "items/" + item + ".json");
            if (found != null) return found;
        }
        return asset("items/" + item + ".json");
    }

    private static JsonObject packAsset(String pack, String path) {
        try (InputStream stream = com.thaumaturgicbases.ThaumaturgicBases.class.getResourceAsStream("/resourcepacks/" + pack + "/assets/" + TARGET + "/" + path)) {
            return stream == null ? null : JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(pack + "/" + path, ex);
        }
    }

    private static JsonObject asset(String path) {
        try (InputStream stream = com.thaumaturgicbases.ThaumaturgicBases.class.getResourceAsStream("/assets/" + TARGET + "/" + path)) {
            if (stream == null) throw new IllegalStateException("Missing asset " + TARGET + ":" + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(path, ex);
        }
    }

    private static void netherTreeAspects(GameTestHelper h) {
        String fire = "thaumaturge:ignis";
        if (ModList.get().isLoaded("forsakenmagic")) fire = "forsakenmagic:infernus";
        else if (ModList.get().isLoaded("forbidden")) fire = "forbidden:infernus";
        for (String path : java.util.List.of("nether_log", "stripped_nether_log", "nether_leaves")) {
            var key = Identifier.fromNamespaceAndPath(TARGET, path);
            var item = BuiltInRegistries.ITEM.getOptional(key).orElseThrow();
            var aspects = item.builtInRegistryHolder().getData(AspectDataMaps.BASE_ASPECTS);
            h.assertTrue(aspects != null, "Missing base aspects for " + key);
            var amounts = new java.util.HashMap<String, Integer>();
            for (var entry : aspects.entries()) {
                amounts.put(entry.aspect().unwrapKey().orElseThrow().identifier().toString(), entry.amount());
            }
            boolean leaves = path.equals("nether_leaves");
            var expected = java.util.Map.of(fire, leaves ? 1 : 2, "thaumaturge:herba", leaves ? 1 : 4);
            h.assertTrue(expected.equals(amounts), key + " expected " + expected + ", got " + amounts);
        }
    }

    private static void items(GameTestHelper h) {
        netherTreeAspects(h);
        JsonObject lang = asset("lang/en_us.json");
        // Items that come with another mod keep their names and models in that mod's built-in pack.
        for (String pack : COMPAT_PACKS) {
            JsonObject extra = packAsset(pack, "lang/en_us.json");
            if (extra != null) extra.entrySet().forEach(e -> lang.add(e.getKey(), e.getValue()));
        }
        int count = 0;
        for (var item : BuiltInRegistries.ITEM) {
            Identifier key = BuiltInRegistries.ITEM.getKey(item);
            if (!TARGET.equals(key.getNamespace())) continue;
            String description = item.getDescriptionId();
            h.assertTrue(lang.has(description) && !lang.get(description).getAsString().isBlank(), "English name for " + key + " (" + description + ")");
            JsonObject model = itemModel(key.getPath());
            h.assertTrue(model.has("model"), "Item model definition for " + key);
            count++;
        }
        h.assertTrue(count > 0, "The mod registers items");
        LOG.info("CHECKS {} item registry, English names and model definitions: {} checked", TARGET, count);
        h.succeed();
    }

    private static void recipes(GameTestHelper h) {
        var manager = h.getLevel().getServer().getRecipeManager();
        int required = 0, conditionalLoaded = 0, conditionalAbsent = 0;
        var resources = h.getLevel().getServer().getResourceManager().listResources("recipe", key -> TARGET.equals(key.getNamespace()) && key.getPath().endsWith(".json"));
        for (var entry : resources.entrySet()) {
            Identifier file = entry.getKey();
            JsonObject json;
            try (var reader = entry.getValue().openAsReader()) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(file.toString(), ex);
            }
            String path = file.getPath().substring("recipe/".length(), file.getPath().length() - ".json".length());
            var key = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath(TARGET, path));
            boolean loaded = manager.byKey(key).isPresent();
            if (json.has("neoforge:conditions")) {
                if (loaded) conditionalLoaded++; else conditionalAbsent++;
            } else {
                h.assertTrue(loaded, "Recipe decoded and loaded: " + file);
                required++;
            }
        }
        h.assertTrue(required > 0, "The mod has unconditional recipes to verify");
        LOG.info("CHECKS {} recipes: {} required loaded, {} conditional loaded, {} conditional absent (conditions left to the loader)", TARGET, required, conditionalLoaded, conditionalAbsent);
        h.succeed();
    }
}
