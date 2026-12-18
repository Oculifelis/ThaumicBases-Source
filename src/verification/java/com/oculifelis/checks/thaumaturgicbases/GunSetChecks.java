package com.oculifelis.checks.thaumaturgicbases;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.entity.trait.MobTraits;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaList;
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.api.research.ResearchParent;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.entity.champion.ChampionHelper;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionInput;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTMobEffects;
import com.thaumaturgicbases.compat.thaumictinkerer.AwakenedRevolverItem;
import com.thaumaturgicbases.revolver.AmmoJarMenu;
import com.thaumaturgicbases.revolver.GunCooldown;
import com.thaumaturgicbases.revolver.RevolverBullet;
import com.thaumaturgicbases.revolver.RevolverItem;
import com.thaumaturgicbases.revolver.RevolverUpgrade;
import com.thaumaturgicbases.revolver.TBRevolver;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import com.mojang.authlib.GameProfile;
import net.minecraft.world.entity.Entity;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Checks for the revolver frames that come with Primal Artifice (Alchemium, Bismuth, Mirror) and Tainted Magic (Taint
 * Crystal, Echo, Hollow), and the Ichorium Frame and Awakened Ichorium Revolver that come with Thaumic Tinkerer. The frame tests are registered only when their mod is loaded; {@code gun_sets_gating} runs
 * either way and checks that a set is there exactly when its mod is.
 */
final class GunSetChecks {
    private static final String TB = "thaumaturgicbases";
    private static final String PA = "primalartifice";
    private static final String TM = "taintedmagic";
    private static final List<String> PRIMAL = List.of("alchemium", "bismuth", "mirror");
    private static final List<String> TAINTED = List.of("taint_crystal", "echo", "hollow");
    private static final String TK = "thaumaturgictinkerer";
    private static final List<String> TINKERER = List.of("ichorium");
    private static final String FA = "fieldframe_arcana";
    private static final List<String> RF = List.of("dynamo", "capacitor", "arc");
    /** Frames that fit only the revolver. */
    private static final List<String> REVOLVER_ONLY = List.of("ichorium");
    private static final String AWAKENED = "awakened_ichorium_revolver";
    /** Tests that need no shooting range. */
    private static final List<String> ARENA = List.of("gun_sets_gating", "awakened_recipe", "awakened_mode_switch", "rf_dynamo",
            "alchemium_reload", "alchemium_has_a_source");
    private static final List<String> ALONE = List.of("alchemium_ignis", "alchemium_aqua", "alchemium_terra", "alchemium_aer",
            "alchemium_ordo", "alchemium_perditio", "alchemium_plain_aversio", "awakened_storm", "rf_capacitor", "rf_arc");

    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, VerificationChecks.ID);
    /** Test name, function and most ticks, for each test; the set's mod, or null when it always runs. */
    private record Check(String name, Consumer<GameTestHelper> run, int ticks, String mod, boolean required) {
        Check(String name, Consumer<GameTestHelper> run, int ticks, String mod) {
            this(name, run, ticks, mod, true);
        }
    }

    private static final List<Check> CHECKS = List.of(
            new Check("gun_sets_gating", GunSetChecks::gating, 20, null),
            new Check("primal_frames_smith", h -> smithAll(h, PRIMAL), 20, PA),
            new Check("alchemium_reload", GunSetChecks::alchemium, 20, PA),
            new Check("alchemium_has_a_source", GunSetChecks::alchemiumSource, 20, PA),
            new Check("bismuth_cracks_armor", GunSetChecks::bismuth, 200, PA),
            new Check("mirror_bounce", GunSetChecks::mirrorBounce, 60, PA),
            new Check("mirror_range", GunSetChecks::mirrorRange, 60, PA),
            new Check("alchemium_ignis", h -> primalShot(h, "ignis"), 60, PA),
            new Check("alchemium_aqua", h -> primalShot(h, "aqua"), 60, PA),
            new Check("alchemium_terra", h -> primalShot(h, "terra"), 60, PA),
            new Check("alchemium_aer", h -> primalShot(h, "aer"), 60, PA),
            new Check("alchemium_ordo", h -> primalShot(h, "ordo"), 60, PA),
            new Check("alchemium_perditio", h -> primalShot(h, "perditio"), 60, PA),
            new Check("alchemium_plain_aversio", GunSetChecks::plainAversio, 60, PA),
            new Check("tainted_frames_smith", h -> smithAll(h, TAINTED), 20, TM),
            new Check("taint_crystal_cloud", GunSetChecks::taintCloud, 120, TM),
            new Check("echo_repeat", GunSetChecks::echo, 100, TM),
            new Check("hollow_two_blocks_split", h -> hollow(h, 2), 40, TM),
            new Check("hollow_three_blocks_stop", h -> hollow(h, 3), 40, TM),
            new Check("ichorium_frame_smith", GunSetChecks::ichoriumSmith, 20, TK),
            new Check("ichorium_kill_refund", GunSetChecks::killRefund, 60, TK),
            new Check("ichorium_warp_hunger", GunSetChecks::warpHunger, 60, TK),
            new Check("awakened_recipe", GunSetChecks::awakenedRecipe, 20, TK),
            new Check("awakened_mode_switch", GunSetChecks::modeSwitch, 20, TK),
            new Check("awakened_titan", GunSetChecks::titan, 80, TK),
            new Check("awakened_tunnel_four_blocks", h -> tunnel(h, 4), 40, TK),
            new Check("awakened_tunnel_five_stop", h -> tunnel(h, 5), 40, TK),
            new Check("awakened_storm", GunSetChecks::storm, 160, TK),
            new Check("rf_frames_smith", h -> smithAll(h, RF), 20, FA),
            new Check("rf_dynamo", GunSetChecks::dynamo, 20, FA),
            new Check("rf_capacitor", GunSetChecks::capacitor, 80, FA),
            new Check("rf_arc", GunSetChecks::arc, 80, FA));

    static {
        for (Check c : CHECKS) FUNCTIONS.register(c.name, () -> c.run);
    }

    private GunSetChecks() {
    }

    static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(GunSetChecks::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("gun_sets"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (Check c : CHECKS) {
            if (c.mod != null && !ModList.get().isLoaded(c.mod)) continue;
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(c.name));
            String structure = c.name.endsWith("smith") || ARENA.contains(c.name) ? "arena" : "gun_range";
            // Tests are batched by environment. Tests whose shots push, lift or arc get an environment of their own, so they
            // run alone, out of reach of every other test's mobs and shots.
            Holder<TestEnvironmentDefinition<?>> env = ALONE.contains(c.name)
                    ? event.registerEnvironment(id("gun_sets_" + c.name), new TestEnvironmentDefinition.AllOf(List.of()))
                    : environment;
            event.registerTest(id(c.name), new FunctionGameTestInstance(function, new TestData<>(env, id(structure), c.ticks, 0, c.required)));
        }
    }

    // ---- registration and smithing ----

    /** Each set registers its items, upgrades, recipes (and Bismuth's effect) exactly when its mod is loaded. */
    private static void gating(GameTestHelper h) {
        var level = h.getLevel();
        var upgrades = level.registryAccess().lookupOrThrow(RevolverUpgrade.REGISTRY_KEY);
        var recipes = level.getServer().getRecipeManager();
        int checked = 0;
        for (var set : Map.of(PA, PRIMAL, TM, TAINTED, TK, TINKERER, FA, RF).entrySet()) {
            boolean loaded = ModList.get().isLoaded(set.getKey());
            for (String frame : set.getValue()) {
                Identifier item = tb("revolver_frame_" + frame);
                h.assertTrue(BuiltInRegistries.ITEM.containsKey(item) == loaded, item + " registered only with " + set.getKey());
                h.assertTrue(upgrades.get(ResourceKey.create(RevolverUpgrade.REGISTRY_KEY, tb(frame))).isPresent() == loaded,
                        "Upgrade " + frame + " loaded only with " + set.getKey());
                for (String recipe : List.of("smithing/revolver_frame_" + frame, "smithing/musket_frame_" + frame, "infusion/revolver_frame_" + frame)) {
                    boolean expect = loaded && !(REVOLVER_ONLY.contains(frame) && recipe.startsWith("smithing/musket"));
                    h.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, tb(recipe))).isPresent() == expect,
                            "Recipe " + recipe + (expect ? " loaded" : " not loaded") + " with " + set.getKey() + (loaded ? "" : " missing"));
                }
                checked++;
            }
        }
        h.assertTrue(BuiltInRegistries.MOB_EFFECT.containsKey(tb("cracked_armor")) == ModList.get().isLoaded(PA),
                "Cracked Armor registered only with Primal Artifice");
        boolean tk = ModList.get().isLoaded(TK);
        h.assertTrue(BuiltInRegistries.ITEM.containsKey(tb(AWAKENED)) == tk, "The awakened revolver registered only with Thaumic Tinkerer");
        h.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, tb("infusion/" + AWAKENED))).isPresent() == tk,
                "The awakened revolver's infusion loaded only with Thaumic Tinkerer");
        VerificationChecks.LOG.info("CHECKS gun sets: Primal Artifice {}, Tainted Magic {}, Thaumic Tinkerer {}, Fieldframe Arcana {}, {} frames checked",
                ModList.get().isLoaded(PA), ModList.get().isLoaded(TM), tk, ModList.get().isLoaded(FA), checked);
        IaaChecks.assertGating(h);
        h.succeed();
    }

    private static void smithAll(GameTestHelper h, List<String> frames) {
        for (String frame : frames) {
            smith(h, frame, TBRevolver.REVOLVER.get());
            smith(h, frame, TBRevolver.MUSKET.get());
        }
        h.succeed();
    }

    /** Smiths the frame onto a bare gun through the loaded recipe and checks what comes out. */
    private static ItemStack smith(GameTestHelper h, String frame, Item gun) {
        var level = h.getLevel();
        Item frameItem = BuiltInRegistries.ITEM.getOptional(tb("revolver_frame_" + frame)).orElse(null);
        h.assertTrue(frameItem != null, "Frame item " + frame + " registered");
        var input = new SmithingRecipeInput(new ItemStack(frameItem), new ItemStack(gun), new ItemStack(TTItems.SALIS_MUNDUS.get()));
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, level);
        h.assertTrue(recipe.isPresent(), "A smithing recipe fits " + frame + " to the " + BuiltInRegistries.ITEM.getKey(gun));
        ItemStack out = recipe.get().value().assemble(input);
        h.assertTrue(out.is(gun), "Smithing " + frame + " keeps the gun");
        var fitted = out.get(TBRevolver.SLOT_COMPONENTS.get(TBRevolver.FRAME_SLOT).get());
        h.assertTrue(fitted != null && fitted.upgrade().equals(tb(frame)) && fitted.level() == 1, "Smithing fits the " + frame + " frame");
        RevolverUpgrade.Frame numbers = RevolverItem.frame(out, level.registryAccess());
        var expected = level.registryAccess().lookupOrThrow(RevolverUpgrade.REGISTRY_KEY)
                .getOrThrow(ResourceKey.create(RevolverUpgrade.REGISTRY_KEY, tb(frame))).value().gun();
        h.assertTrue(numbers.equals(gun == TBRevolver.MUSKET.get() ? expected.musket().orElseThrow() : expected.frame().orElseThrow()),
                "The " + frame + " frame's numbers apply to the gun");
        h.assertTrue(!numbers.special().equals(RevolverUpgrade.Special.NONE), "The " + frame + " frame has its trick");
        if (gun == TBRevolver.REVOLVER.get()) {
            h.assertTrue(RevolverItem.frameItem(out, level.registryAccess()).is(frameItem), "The " + frame + " frame comes back off the gun");
            var again = new SmithingRecipeInput(new ItemStack(frameItem), out.copy(), new ItemStack(TTItems.SALIS_MUNDUS.get()));
            h.assertTrue(level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMITHING, again, level).isEmpty(),
                    "A gun that has the " + frame + " frame takes no second one");
        }
        return out;
    }

    // ---- Alchemium ----

    /** Breakdown steps from the primals, worked out here on its own: 0 for a primal, else one more than its deepest part. */
    private static int depth(Holder<IAspect> aspect, int guard) {
        var parts = aspect.value().components();
        if (parts.isEmpty() || guard > 32) return 0;
        int deepest = 0;
        for (var p : parts) deepest = Math.max(deepest, depth(p, guard + 1));
        return deepest + 1;
    }

    /** Every primal an aspect breaks down into, worked out here on its own. */
    private static java.util.Set<Holder<IAspect>> primalsOf(Holder<IAspect> aspect, int guard) {
        var parts = aspect.value().components();
        if (parts.isEmpty() || guard > 64) return java.util.Set.of(aspect);
        java.util.Set<Holder<IAspect>> out = new java.util.HashSet<>();
        for (var p : parts) out.addAll(primalsOf(p, guard + 1));
        return out;
    }

    /** The owner's rule: primal points per Aversio, as the frame's data gives it. */
    private static final int PRIMAL_POINTS = 2;

    /**
     * The frame's data holds the rate, old forms of the field still load, and every loaded aspect breaks down into a
     * primal of its own tree, a primal into itself.
     */
    private static void alchemiumSource(GameTestHelper h) {
        var registries = h.getLevel().registryAccess();
        ItemStack gun = smith(h, "alchemium", TBRevolver.REVOLVER.get());
        var alchemy = RevolverItem.alchemy(gun, registries);
        h.assertTrue(alchemy.isPresent(), "The Alchemium frame breaks essentia down");
        h.assertTrue(alchemy.get().primalPointsPerAversio() == PRIMAL_POINTS,
                "The Alchemium frame's data gives " + PRIMAL_POINTS + " primal points per Aversio (" + alchemy.get() + ")");
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        var codec = RevolverUpgrade.Alchemy.FIELD_CODEC;
        h.assertTrue(codec.parse(ops, new com.google.gson.JsonPrimitive(true)).getOrThrow().equals(java.util.Optional.of(RevolverUpgrade.Alchemy.DEFAULT))
                && RevolverUpgrade.Alchemy.DEFAULT.primalPointsPerAversio() == 2, "An old \"alchemy\": true still loads, with 2");
        h.assertTrue(codec.parse(ops, com.google.gson.JsonParser.parseString("{\"primal\": 4, \"per_depth\": [2, 4]}")).getOrThrow()
                .equals(java.util.Optional.of(RevolverUpgrade.Alchemy.DEFAULT)), "The old per-depth object still loads, with the default");
        h.assertTrue(codec.parse(ops, com.google.gson.JsonParser.parseString("{\"primal_points_per_aversio\": 5}")).getOrThrow()
                .equals(java.util.Optional.of(new RevolverUpgrade.Alchemy(5))), "The rate is read from the JSON");
        h.assertTrue(codec.parse(ops, new com.google.gson.JsonPrimitive(false)).getOrThrow().isEmpty(), "\"alchemy\": false turns it off");
        int aspects = 0;
        int compounds = 0;
        for (var a : registries.lookupOrThrow(IAspect.REGISTRY_KEY).listElements().toList()) {
            var tree = primalsOf(a, 0);
            h.assertTrue(RevolverItem.primals(a).equals(tree), "The primals of " + a.getRegisteredName());
            java.util.Set<Holder<IAspect>> seen = new java.util.HashSet<>();
            // One stream per aspect: the first draw of seeds 0..63 is nearly the same for small seeds.
            net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(a.getRegisteredName().hashCode());
            for (int draw = 0; draw < 64; draw++) {
                Holder<IAspect> got = RevolverItem.breakDown(a, random);
                h.assertTrue(got.value().components().isEmpty() && tree.contains(got),
                        a.getRegisteredName() + " broke down into " + got.getRegisteredName() + ", not a primal of its tree " + tree);
                seen.add(got);
            }
            if (a.value().components().isEmpty()) h.assertTrue(seen.equals(java.util.Set.of(a)), "A primal gives itself: " + a.getRegisteredName());
            else if (tree.size() > 1) {
                h.assertTrue(seen.size() > 1, a.getRegisteredName() + " gives more than one primal over 64 draws (" + seen + ")");
                compounds++;
            }
            aspects++;
        }
        VerificationChecks.LOG.info("CHECKS Alchemium breakdown: {} aspects, {} compounds with more than one primal", aspects, compounds);
        h.assertTrue(compounds > 0, "Compounds are loaded");
        h.succeed();
    }

    private static ItemStack jarOf(Holder<IAspect> aspect, int amount) {
        ItemStack jar = new ItemStack(TTItems.JAR_NORMAL.get());
        jar.set(TTDataComponents.ESSENTIA_CONTENTS.get(), new EssentiaList(AspectList.of(new AspectInstance(aspect, amount))));
        return jar;
    }

    private static ItemStack loaded(ItemStack gun, ItemStack jar) {
        ItemStack out = gun.copy();
        out.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(List.of(jar, ItemStack.EMPTY, ItemStack.EMPTY)));
        out.set(TBRevolver.SHOTS.get(), 0);
        return out;
    }

    private static int held(ItemStack gun, Holder<IAspect> aspect) {
        NonNullList<ItemStack> jars = RevolverItem.jars(gun);
        EssentiaList list = jars.get(0).get(TTDataComponents.ESSENTIA_CONTENTS.get());
        return list == null ? 0 : list.contents().amountOf(aspect);
    }

    /** Fires (reloads, when empty) the gun in the player's hand and gives back the gun. */
    private static ItemStack pull(ServerLevel level, Player player, ItemStack gun, List<InteractionResult> results) {
        ItemStack before = player.getItemInHand(InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        results.add(gun.getItem().use(level, player, InteractionHand.MAIN_HAND));
        GunCooldown.clear(gun);
        ItemStack after = player.getItemInHand(InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, before);
        return after;
    }

    private static Identifier primal(ItemStack gun) {
        return gun.get(TBRevolver.ALCHEMY_PRIMAL.get());
    }

    private static boolean inTree(Identifier primal, Holder<IAspect> aspect) {
        return primal != null && primalsOf(aspect, 0).stream().anyMatch(p -> p.is(primal));
    }

    private static void alchemium(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        player.snapTo(h.absoluteVec(new Vec3(1.5, 0, 1.5)));
        BlockPos here = player.blockPosition();
        ItemStack alchemium = smith(h, "alchemium", TBRevolver.REVOLVER.get());
        ItemStack standard = new ItemStack(TBRevolver.REVOLVER.get());
        int need = RevolverItem.reload(alchemium, level.registryAccess()).aversio();
        int shots = RevolverItem.reload(alchemium, level.registryAccess()).shots();
        int cost = need * PRIMAL_POINTS;
        Holder<IAspect> aversio = Aspects.resolve(level, TTAspects.AVERSIO);
        Holder<IAspect> ignis = Aspects.resolve(level, TTAspects.IGNIS);
        Holder<IAspect> victus = Aspects.resolve(level, TTAspects.VICTUS);
        h.assertTrue(depth(ignis, 0) == 0 && depth(victus, 0) == 1, "Ignis is a primal and Victus a compound of two primals");

        // One aspect of each depth, Ignis and Victus first.
        var aspects = level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY);
        Map<Integer, Holder<IAspect>> byDepth = new java.util.TreeMap<>(Map.of(0, ignis, 1, victus));
        for (var a : aspects.listElements().toList()) {
            if (!a.is(TTAspects.AVERSIO)) byDepth.putIfAbsent(depth(a, 0), a);
        }
        h.assertTrue(byDepth.containsKey(2), "A compound of depth 2 is loaded");
        Holder<IAspect> deeper = byDepth.get(2);
        float flux = AuraHelper.getFlux(level, here);
        float vis = AuraHelper.getVis(level, here);
        for (var e : byDepth.entrySet()) {
            Holder<IAspect> aspect = e.getValue();
            int start = cost * 2 + 3;
            List<InteractionResult> results = new ArrayList<>();
            ItemStack gun = pull(level, player, loaded(alchemium, jarOf(aspect, start)), results);
            h.assertTrue(results.get(0).consumesAction(), "Alchemium reloads from " + aspect.getRegisteredName());
            h.assertTrue(gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == shots, "Alchemium loads " + shots + " shots from " + aspect.getRegisteredName());
            h.assertTrue(held(gun, aspect) == start - cost, "A reload from " + aspect.getRegisteredName() + " (depth " + e.getKey() + ") takes "
                    + cost + " points, took " + (start - held(gun, aspect)));
            h.assertTrue(inTree(primal(gun), aspect), "A reload from " + aspect.getRegisteredName() + " notes a primal of its tree, not " + primal(gun));
            if (e.getKey() == 0) h.assertTrue(aspect.is(primal(gun)), "A primal jar gives its own primal, not " + primal(gun));
            ItemStack plain = pull(level, player, loaded(standard, jarOf(aspect, start)), results);
            h.assertTrue(plain.getOrDefault(TBRevolver.SHOTS.get(), 0) == 0 && held(plain, aspect) == start,
                    "A standard frame does not reload from " + aspect.getRegisteredName());
            ItemStack shortJar = pull(level, player, loaded(alchemium, jarOf(aspect, cost - 1)), results);
            h.assertTrue(shortJar.getOrDefault(TBRevolver.SHOTS.get(), 0) == 0 && held(shortJar, aspect) == cost - 1,
                    "Alchemium does not reload from too little " + aspect.getRegisteredName());
        }
        h.assertTrue(RevolverItem.usableJar(jarOf(ignis, 8), RevolverItem.alchemy(alchemium, level.registryAccess()), level.registryAccess())
                && !RevolverItem.usableJar(jarOf(ignis, 8), RevolverItem.alchemy(standard, level.registryAccess()), level.registryAccess()),
                "The ammo screen takes a primal jar only with Alchemium");

        // The rate comes from the frame's data: another rate takes another number of points.
        var five = RevolverItem.draw(List.of(jarOf(victus, 64)), need, level.registryAccess(), java.util.Optional.of(new RevolverUpgrade.Alchemy(5)));
        h.assertTrue(five.isPresent() && five.get().points() == need * 5 && five.get().alchemy(), "At 5 primal points per Aversio a reload takes " + (need * 5));

        // Plain Aversio goes first, one for one: from a later jar, and from a jar that also holds a compound.
        ItemStack two = alchemium.copy();
        two.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(List.of(jarOf(victus, 64), jarOf(aversio, need + 5), ItemStack.EMPTY)));
        two.set(TBRevolver.SHOTS.get(), 0);
        two.set(TBRevolver.ALCHEMY_PRIMAL.get(), ignis.unwrapKey().orElseThrow().identifier());
        two = pull(level, player, two, new ArrayList<>());
        NonNullList<ItemStack> jars = RevolverItem.jars(two);
        h.assertTrue(two.getOrDefault(TBRevolver.SHOTS.get(), 0) == shots, "Alchemium reloads with Aversio in the second jar");
        h.assertTrue(jars.get(0).get(TTDataComponents.ESSENTIA_CONTENTS.get()).contents().amountOf(victus) == 64
                && jars.get(1).get(TTDataComponents.ESSENTIA_CONTENTS.get()).contents().amountOf(aversio) == 5,
                "Plain Aversio in a later jar is used first, one point for one");
        h.assertTrue(primal(two) == null, "A plain Aversio reload notes no primal");
        ItemStack mixed = new ItemStack(TTItems.JAR_NORMAL.get());
        mixed.set(TTDataComponents.ESSENTIA_CONTENTS.get(), new EssentiaList(AspectList.of(new AspectInstance(victus, 64), new AspectInstance(aversio, need))));
        ItemStack fromMixed = pull(level, player, loaded(alchemium, mixed), new ArrayList<>());
        h.assertTrue(held(fromMixed, victus) == 64 && held(fromMixed, aversio) == 0, "A jar of Aversio and Victus gives up its Aversio first");

        // Reloading straight from a jar block, the way a player does it.
        BlockPos jarLocal = new BlockPos(1, 0, 1);
        h.setBlock(jarLocal, TTBlocks.JAR_NORMAL.get());
        BlockPos jarPos = h.absolutePos(jarLocal);
        var jar = (IAspectContainer) level.getBlockEntity(jarPos);
        int fill = cost + 5;
        h.assertTrue(jar.fill(deeper, fill) == 0, "Fill the jar block with " + fill + " " + deeper.getRegisteredName());
        ItemStack gun = alchemium.copy();
        gun.set(TBRevolver.SHOTS.get(), 0);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        var hit = new BlockHitResult(jarPos.getCenter(), Direction.UP, jarPos, false);
        InteractionResult r = gun.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertTrue(r.consumesAction() && gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == shots, "Alchemium reloads from a jar block of " + deeper.getRegisteredName());
        h.assertTrue(jar.amountOf(deeper) == fill - cost, "A jar-block reload takes " + cost + " points, took " + (fill - jar.amountOf(deeper)));
        h.assertTrue(inTree(primal(gun), deeper), "A jar-block reload notes a primal of " + deeper.getRegisteredName() + "'s tree, not " + primal(gun));

        h.assertTrue(AuraHelper.getFlux(level, here) == flux, "Alchemium reloads add no flux (" + flux + " before, " + AuraHelper.getFlux(level, here) + " after)");
        h.assertTrue(AuraHelper.getVis(level, here) == vis, "Alchemium reloads leave the aura's vis alone");
        VerificationChecks.LOG.info("CHECKS Alchemium: depths {} ({}) reload at {} points per Aversio, {} needed a reload", byDepth.keySet(),
                byDepth.values().stream().map(Holder::getRegisteredName).toList(), PRIMAL_POINTS, need);
        h.succeed();
    }

    // ---- shots ----

    private static ItemStack gun(GameTestHelper h, String frame) {
        ItemStack gun = smith(h, frame, TBRevolver.REVOLVER.get());
        gun.set(TBRevolver.SHOTS.get(), 2);
        return gun;
    }

    /** A shot of {@code gun} by {@code shooter} from {@code from} toward {@code at}, both in test coordinates. */
    private static RevolverBullet fire(GameTestHelper h, Player shooter, ItemStack gun, Vec3 from, Vec3 at) {
        ServerLevel level = h.getLevel();
        Vec3 start = h.absoluteVec(from);
        var bullet = new RevolverBullet(level, shooter, gun, start, h.absoluteVec(at).subtract(start), false, -1);
        level.addFreshEntity(bullet);
        return bullet;
    }

    /**
     * A mob standing still at {@code x, z}. Thaumaturge rolls every monster that joins a level for champion traits, which
     * change its health, armour and the damage it takes, so the roll is marked done before it joins: no test mob is a champion.
     */
    private static <T extends Mob> T mob(GameTestHelper h, EntityType<T> type, double x, double z) {
        ServerLevel level = h.getLevel();
        T mob = type.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        h.assertTrue(mob != null, "Could not make a " + type);
        mob.setPersistenceRequired();
        Vec3 at = h.absoluteVec(new Vec3(x, 0.0, z));
        mob.snapTo(at.x, at.y, at.z, 0.0F, 0.0F);
        ChampionHelper.markRolled(mob);
        level.addFreshEntityWithPassengers(mob);
        // Some mobs join wearing random armour, which would change the damage they take. Test mobs wear nothing.
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) mob.setItemSlot(slot, ItemStack.EMPTY);
        mob.removeFreeWill();
        h.assertTrue(!MobTraits.isChampion(mob), "A test mob is never a champion");
        return mob;
    }

    private static Vec3 centre(GameTestHelper h, LivingEntity e) {
        return h.relativeVec(e.getBoundingBox().getCenter());
    }

    private static boolean hurt(LivingEntity e) {
        return e.getHealth() < e.getMaxHealth();
    }

    private static void bismuth(GameTestHelper h) {
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        ItemStack gun = gun(h, "bismuth");
        var crack = BuiltInRegistries.MOB_EFFECT.get(tb("cracked_armor")).orElseThrow();
        var golem = mob(h, EntityType.IRON_GOLEM, 8.5, 4.5);
        golem.getAttribute(Attributes.ARMOR).setBaseValue(10.0);
        Vec3 from = new Vec3(3.5, 1.2, 4.5);
        double[] armour = {8.0, 6.0, 4.0, 4.0};
        var seq = h.startSequence();
        for (int i = 0; i < 4; i++) {
            final int shot = i;
            seq.thenExecuteAfter(shot == 0 ? 1 : 12, () -> fire(h, player, gun, from, centre(h, golem)))
                    .thenExecuteAfter(4, () -> {
                        var now = golem.getEffect(crack);
                        int level = Math.min(shot, 2);
                        h.assertTrue(now != null && now.getAmplifier() == level, "Hit " + (shot + 1) + " gives Cracked Armor "
                                + (level + 1) + ", has " + (now == null ? "none" : now.getAmplifier() + 1));
                        h.assertTrue(now.getDuration() > 90, "Each hit starts Cracked Armor's time over (" + now.getDuration() + " left)");
                        h.assertTrue(Math.abs(golem.getAttributeValue(Attributes.ARMOR) - armour[shot]) < 1.0E-6, "After hit " + (shot + 1)
                                + " the golem's armour is " + armour[shot] + ", is " + golem.getAttributeValue(Attributes.ARMOR));
                    });
        }
        seq.thenExecuteAfter(80, () -> h.assertTrue(golem.hasEffect(crack), "Cracked Armor still on 84 ticks after the last hit"))
                .thenExecuteAfter(20, () -> {
                    h.assertTrue(!golem.hasEffect(crack), "Cracked Armor runs out 100 ticks after the last hit");
                    h.assertTrue(Math.abs(golem.getAttributeValue(Attributes.ARMOR) - 10.0) < 1.0E-6, "Armour comes back when Cracked Armor runs out");
                })
                .thenSucceed();
    }

    /** Mirror: a hit sends one shot on to the nearest other enemy within 8 blocks, and that shot bounces no further. */
    private static void mirrorBounce(GameTestHelper h) {
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        ItemStack gun = gun(h, "mirror");
        var first = mob(h, EntityType.HUSK, 8.5, 4.5);
        var second = mob(h, EntityType.HUSK, 8.5, 8.0);
        var third = mob(h, EntityType.HUSK, 16.5, 8.0);
        h.startSequence().thenExecuteAfter(1, () -> fire(h, player, gun, new Vec3(2.5, 1.0, 4.5), centre(h, first)))
                .thenExecuteAfter(20, () -> {
                    h.assertTrue(hurt(first), "The Mirror shot hits its target");
                    h.assertTrue(hurt(second), "The Mirror shot bounces to the nearest other enemy");
                    h.assertTrue(!hurt(third), "The bounced shot bounces no further");
                }).thenSucceed();
    }

    private static void mirrorRange(GameTestHelper h) {
        var player = FakePlayerFactory.getMinecraft(h.getLevel());
        ItemStack gun = gun(h, "mirror");
        var first = mob(h, EntityType.HUSK, 8.5, 4.5);
        var far = mob(h, EntityType.HUSK, 16.5, 8.5);
        h.startSequence().thenExecuteAfter(1, () -> fire(h, player, gun, new Vec3(2.5, 1.0, 4.5), centre(h, first)))
                .thenExecuteAfter(20, () -> {
                    h.assertTrue(hurt(first), "The Mirror shot hits its target");
                    h.assertTrue(!hurt(far), "No bounce to an enemy more than 8 blocks away (" + far.distanceTo(first) + ")");
                }).thenSucceed();
    }

    /** Taint Crystal: a hit leaves a flux taint cloud on the target that taints what stands in it, then fades. */
    private static void taintCloud(GameTestHelper h) {
        var level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack gun = gun(h, "taint_crystal");
        var target = mob(h, EntityType.HUSK, 8.5, 4.5);
        var near = mob(h, EntityType.HUSK, 9.5, 6.0);
        AABB area = h.getBounds();
        h.startSequence().thenExecuteAfter(1, () -> fire(h, player, gun, new Vec3(2.5, 1.0, 4.5), centre(h, target)))
                .thenExecuteAfter(4, () -> {
                    h.assertTrue(hurt(target), "The Taint Crystal shot hits");
                    List<AreaEffectCloud> clouds = level.getEntitiesOfClass(AreaEffectCloud.class, area);
                    h.assertTrue(clouds.size() == 1, "One cloud is left on the target, found " + clouds.size());
                    var cloud = clouds.get(0);
                    var potion = cloud.get(DataComponents.POTION_CONTENTS);
                    h.assertTrue(potion != null && potion.customEffects().stream().anyMatch(e -> e.getEffect().is(TTMobEffects.FLUX_TAINT)),
                            "The cloud carries Flux Taint");
                    h.assertTrue(cloud.distanceTo(target) < 1.0, "The cloud sits on the target");
                    h.assertTrue(cloud.getRadius() > 2.0F && cloud.getRadius() <= 2.5F, "The cloud is 2.5 across at first, is " + cloud.getRadius());
                    h.assertTrue(cloud.getDuration() == 60, "The cloud lasts 60 ticks");
                })
                .thenExecuteAfter(16, () -> h.assertTrue(near.hasEffect(TTMobEffects.FLUX_TAINT), "A mob standing in the cloud gets Flux Taint"))
                .thenExecuteAfter(50, () -> h.assertTrue(level.getEntitiesOfClass(AreaEffectCloud.class, area).isEmpty(), "The cloud is gone after 60 ticks"))
                .thenSucceed();
    }

    /** Echo: one second after a shot, a second shot comes from where the shooter stood; it costs nothing and does not echo. */
    private static void echo(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // A fake player put into the level, so the echo can find its shooter by id the way it does a real one.
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("checks_echo".getBytes(StandardCharsets.UTF_8)), "checks_echo"));
        level.addNewPlayer(player);
        Vec3 stand = h.absoluteVec(new Vec3(1.5, 0, 4.5));
        player.snapTo(stand.x, stand.y, stand.z, -90.0F, 0.0F);
        player.setYHeadRot(-90.0F);
        ItemStack gun = gun(h, "echo");
        Map<Integer, long[]> seen = new HashMap<>();
        Map<Integer, Vec3> where = new HashMap<>();
        AABB area = h.getBounds();
        long[] fired = {-1};
        h.onEachTick(() -> {
            for (RevolverBullet b : level.getEntitiesOfClass(RevolverBullet.class, area)) {
                if (seen.putIfAbsent(b.getId(), new long[] {level.getGameTime()}) == null) where.put(b.getId(), b.position());
            }
        });
        h.startSequence().thenExecuteAfter(1, () -> {
                    player.setItemInHand(InteractionHand.MAIN_HAND, gun);
                    InteractionResult r = gun.getItem().use(level, player, InteractionHand.MAIN_HAND);
                    fired[0] = level.getGameTime();
                    h.assertTrue(r.consumesAction(), "The Echo gun fires");
                    h.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).getOrDefault(TBRevolver.SHOTS.get(), 0) == 1, "The shot costs one shot");
                })
                .thenExecuteAfter(15, () -> h.assertTrue(seen.size() == 1, "Only the first shot before the echo, saw " + seen.size()))
                .thenExecuteAfter(45, () -> {
                    h.assertTrue(seen.size() == 2, "Exactly one echo shot, saw " + (seen.size() - 1));
                    var echo = seen.entrySet().stream().max(java.util.Comparator.comparingLong(e -> e.getValue()[0])).orElseThrow();
                    long after = echo.getValue()[0] - fired[0];
                    h.assertTrue(after >= 19 && after <= 22, "The echo comes 20 ticks after the shot, came after " + after);
                    double off = where.get(echo.getKey()).distanceTo(player.getEyePosition());
                    h.assertTrue(off < 4.5, "The echo starts where the shooter stood, was " + off + " away when first seen");
                    h.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).getOrDefault(TBRevolver.SHOTS.get(), 0) == 1,
                            "The echo shot costs nothing");
                    level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                })
                .thenSucceed();
    }

    /**
     * Hollow: a shot passes through a wall up to two blocks thick and splits into three when it comes out; a thicker
     * wall stops it.
     */
    private static void hollow(GameTestHelper h, int thick) {
        ServerLevel level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack gun = gun(h, "hollow");
        for (int x = 6; x < 6 + thick; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z = 1; z < 8; z++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
        }
        var behind = mob(h, EntityType.HUSK, 15.5, 4.5);
        double past = h.absoluteVec(new Vec3(6 + thick, 0, 0)).x;
        AABB area = h.getBounds();
        Map<Integer, Boolean> out = new HashMap<>();
        h.onEachTick(() -> {
            for (RevolverBullet b : level.getEntitiesOfClass(RevolverBullet.class, area)) {
                if (b.getX() > past) out.put(b.getId(), Boolean.TRUE);
            }
        });
        h.startSequence().thenExecuteAfter(1, () -> fire(h, player, gun, new Vec3(2.5, 1.5, 4.5), new Vec3(15.5, 1.5, 4.5)))
                .thenExecuteAfter(12, () -> {
                    if (thick <= 2) {
                        h.assertTrue(out.size() == 3, "The Hollow shot comes out of a " + thick + "-block wall as three, saw " + out.size());
                        h.assertTrue(hurt(behind), "The shot that comes through still hits");
                    } else {
                        h.assertTrue(out.isEmpty(), "A " + thick + "-block wall stops the Hollow shot, saw " + out.size() + " come out");
                        h.assertTrue(!hurt(behind), "Nothing comes through a " + thick + "-block wall");
                        h.assertTrue(level.getEntitiesOfClass(RevolverBullet.class, area).isEmpty(), "The stopped shot is gone");
                    }
                }).thenSucceed();
    }

    // ---- Thaumic Tinkerer: Ichorium Frame and Awakened Ichorium Revolver ----

    /** A fake player of its own, put into the level and standing at the range's firing spot facing down it. */
    private static ServerPlayer shooter(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
        level.addNewPlayer(player);
        Vec3 stand = h.absoluteVec(new Vec3(1.5, 0, 4.5));
        player.snapTo(stand.x, stand.y, stand.z, -90.0F, 0.0F);
        player.setYHeadRot(-90.0F);
        return player;
    }

    private static void leave(GameTestHelper h, ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }

    private static ItemStack awakened(int mode) {
        ItemStack gun = new ItemStack(BuiltInRegistries.ITEM.getOptional(tb(AWAKENED)).orElseThrow());
        gun.set(TBRevolver.AWAKENED_MODE.get(), mode);
        gun.set(TBRevolver.SHOTS.get(), 3);
        return gun;
    }

    private static float lost(LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    private static <T extends Mob> T tough(GameTestHelper h, EntityType<T> type, double x, double z, double health, double armour) {
        T mob = mob(h, type, x, z);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth((float) health);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(armour);
        return mob;
    }

    /** The Ichorium Frame fits the revolver only, with its numbers and tricks from the frame data. */
    private static void ichoriumSmith(GameTestHelper h) {
        var level = h.getLevel();
        ItemStack gun = smith(h, "ichorium", TBRevolver.REVOLVER.get());
        RevolverUpgrade.Frame f = RevolverItem.frame(gun, level.registryAccess());
        h.assertTrue(f.damage() == 26.0F && f.shots() == 3 && f.delay() == 10 && Math.abs(f.speed() - 4.2F) < 1.0E-4F,
                "Ichorium: 26 damage, 3 shots, delay 10, speed 4.2 (" + f + ")");
        var special = f.special();
        h.assertTrue(special.refund().map(r -> r.aversio() == 1).orElse(false), "Ichorium refunds 1 Aversio a kill");
        h.assertTrue(special.warpHunger().map(w -> w.burn() == 1 && w.give() == 1 && w.multiplier() == 1.5F).orElse(false),
                "Ichorium burns 1 temporary warp for 1.5 times the damage, or gives 1");
        h.assertTrue(special.awakened().map(a -> a.equals(RevolverUpgrade.Awakened.DEFAULT)).orElse(false), "Ichorium carries the awakened modes' numbers");
        Item frame = BuiltInRegistries.ITEM.getOptional(tb("revolver_frame_ichorium")).orElseThrow();
        var musket = new SmithingRecipeInput(new ItemStack(frame), new ItemStack(TBRevolver.MUSKET.get()), new ItemStack(TTItems.SALIS_MUNDUS.get()));
        h.assertTrue(level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMITHING, musket, level).isEmpty(), "The Ichorium Frame does not fit the musket");
        h.assertTrue(RevolverItem.frame(new ItemStack(TBRevolver.REVOLVER.get()), level.registryAccess()).special().awakened().isEmpty(),
                "A plain revolver has no awakened modes");
        h.succeed();
    }

    /** A kill puts 1 Aversio back into the held gun's jar; a hit that does not kill puts none. */
    private static void killRefund(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = shooter(h, "checks_refund");
        Holder<IAspect> aversio = Aspects.resolve(level, TTAspects.AVERSIO);
        ItemStack gun = loaded(smith(h, "ichorium", TBRevolver.REVOLVER.get()), jarOf(aversio, 10));
        gun.set(TBRevolver.SHOTS.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        var husk = mob(h, EntityType.HUSK, 8.5, 2.5);
        var golem = tough(h, EntityType.IRON_GOLEM, 8.5, 6.5, 200.0, 0.0);
        Vec3 from = new Vec3(3.5, 1.2, 2.5);
        h.startSequence().thenExecuteAfter(1, () -> fire(h, player, player.getMainHandItem(), from, centre(h, husk)))
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(!husk.isAlive(), "The Ichorium shot kills the husk");
                    h.assertTrue(held(player.getMainHandItem(), aversio) == 11, "A kill puts 1 Aversio back, jar has " + held(player.getMainHandItem(), aversio));
                    fire(h, player, player.getMainHandItem(), new Vec3(3.5, 1.2, 6.5), centre(h, golem));
                })
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(hurt(golem) && golem.isAlive(), "The golem is hit and lives");
                    h.assertTrue(held(player.getMainHandItem(), aversio) == 11, "A hit that does not kill puts no Aversio back");
                    ItemStack empty = smith(h, "ichorium", TBRevolver.REVOLVER.get());
                    empty.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(List.of(new ItemStack(TTItems.JAR_NORMAL.get()), ItemStack.EMPTY, ItemStack.EMPTY)));
                    h.assertTrue(RevolverItem.refund(empty, 1, level.registryAccess()) && held(empty, aversio) == 1, "A refund fills an empty jar too");
                    leave(h, player);
                }).thenSucceed();
    }

    /** Each shot burns 1 temporary warp for 1.5 times the damage; with none, the shot gives 1 instead. */
    private static void warpHunger(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = shooter(h, "checks_warp");
        var warp = WarpHelper.getWarp(player);
        warp.set(WarpType.TEMPORARY, 0);
        ItemStack gun = smith(h, "ichorium", TBRevolver.REVOLVER.get());
        gun.set(TBRevolver.SHOTS.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        AABB area = h.getBounds().inflate(32);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        level.getEntitiesOfClass(RevolverBullet.class, area).forEach(b -> seen.add(b.getId()));
        InteractionResult first = gun.getItem().use(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(first.consumesAction(), "The Ichorium gun fires");
        h.assertTrue(warp.get(WarpType.TEMPORARY) == 1, "With no temporary warp, the shot gives 1, has " + warp.get(WarpType.TEMPORARY));
        var shot = level.getEntitiesOfClass(RevolverBullet.class, area).stream().filter(b -> seen.add(b.getId())).toList();
        h.assertTrue(shot.size() == 1 && shot.get(0).boost() == 1.0F, "That shot gets no bonus");
        shot.forEach(Entity::discard);
        GunCooldown.clear(gun);
        warp.set(WarpType.TEMPORARY, 2);
        gun.getItem().use(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(warp.get(WarpType.TEMPORARY) == 1, "A shot burns 1 temporary warp, left " + warp.get(WarpType.TEMPORARY));
        shot = level.getEntitiesOfClass(RevolverBullet.class, area).stream().filter(b -> seen.add(b.getId())).toList();
        h.assertTrue(shot.size() == 1 && shot.get(0).boost() == 1.5F, "The burning shot does 1.5 times the damage");
        shot.forEach(Entity::discard);
        h.assertTrue(RevolverItem.warpHunger(player, RevolverItem.frame(new ItemStack(TBRevolver.REVOLVER.get()), level.registryAccess())) == 1.0F
                && warp.get(WarpType.TEMPORARY) == 1, "A plain frame neither burns nor gives warp");
        // The bonus lands: the same shot with and without it, at two golems with no armour.
        var plain = tough(h, EntityType.IRON_GOLEM, 8.5, 2.5, 200.0, 0.0);
        var boosted = tough(h, EntityType.IRON_GOLEM, 8.5, 6.5, 200.0, 0.0);
        h.startSequence().thenExecuteAfter(1, () -> {
                    fire(h, player, gun, new Vec3(3.5, 1.2, 2.5), centre(h, plain));
                    fire(h, player, gun, new Vec3(3.5, 1.2, 6.5), centre(h, boosted)).boost(1.5F);
                })
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(Math.abs(lost(plain) - 26.0F) < 0.01F, "The plain shot does 26, did " + lost(plain));
                    h.assertTrue(Math.abs(lost(boosted) - 39.0F) < 0.01F, "The burning shot does 39, did " + lost(boosted));
                    warp.set(WarpType.TEMPORARY, 0);
                    leave(h, player);
                }).thenSucceed();
    }

    /** The awakened revolver's infusion and research load, built on the ichorium-framed revolver. */
    private static void awakenedRecipe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var holder = level.getServer().getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, tb("infusion/" + AWAKENED)));
        h.assertTrue(holder.isPresent() && holder.get().value() instanceof InfusionRecipe, "The awakened revolver's infusion loads");
        InfusionRecipe recipe = (InfusionRecipe) holder.get().value();
        h.assertTrue(recipe.instability() == 15 && recipe.components().size() == 10, "Instability 15 and 10 components, has "
                + recipe.instability() + " and " + recipe.components().size());
        h.assertTrue(recipe.resultItem().is(BuiltInRegistries.ITEM.getOptional(tb(AWAKENED)).orElseThrow()), "The infusion makes the awakened revolver");
        Holder<IAspect> aversio = Aspects.resolve(level, TTAspects.AVERSIO);
        ItemStack ichorium = loaded(smith(h, "ichorium", TBRevolver.REVOLVER.get()), jarOf(aversio, 40));
        h.assertTrue(recipe.catalyst().test(ichorium), "The ichorium-framed revolver is the catalyst");
        h.assertTrue(!recipe.catalyst().test(new ItemStack(TBRevolver.REVOLVER.get())), "A plain revolver is not");
        h.assertTrue(recipe.components().get(2).test(new ItemStack(BuiltInRegistries.ITEM.getOptional(tb("revolver_frame_watcher")).orElseThrow()))
                && recipe.components().get(3).test(new ItemStack(net.minecraft.world.item.Items.GUNPOWDER)), "The Watcher Frame and gunpowder go in");
        ItemStack out = recipe.assemble(new InfusionInput(ichorium, List.of()));
        h.assertTrue(out.is(BuiltInRegistries.ITEM.getOptional(tb(AWAKENED)).orElseThrow()), "Assembling gives the awakened revolver");
        h.assertTrue(AwakenedRevolverItem.mode(out) == 0, "It starts in Titan mode");
        h.assertTrue(RevolverItem.frame(out, level.registryAccess()).special().awakened().isPresent(), "It has the Ichorium Frame");
        ichorium.set(TBRevolver.SHOTS.get(), 2);
        var crafted = net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new com.leclowndu93150.thaumaturge.api.infusion.InfusionCraftedEvent(
                level, h.absolutePos(BlockPos.ZERO), null, ichorium.copy(), out.copy()));
        ItemStack awake = crafted.getResult();
        h.assertTrue(awake.is(out.getItem()) && AwakenedRevolverItem.mode(awake) == 0, "The finished infusion still gives the awakened revolver in Titan mode");
        h.assertTrue(held(awake, aversio) == 40, "The awakened revolver keeps the catalyst's jars");
        h.assertTrue(awake.getOrDefault(TBRevolver.SHOTS.get(), 0) == 2, "The awakened revolver keeps the catalyst's loaded shots");
        h.assertTrue(RevolverItem.frame(awake, level.registryAccess()).special().awakened().isPresent(), "The awakened revolver keeps the Ichorium Frame");
        var entries = level.registryAccess().lookupOrThrow(IResearchEntry.REGISTRY_KEY);
        var entry = entries.get(ResourceKey.create(IResearchEntry.REGISTRY_KEY, tb("ichorium_revolver_awakened")));
        h.assertTrue(entry.isPresent(), "The awakened revolver's research loads");
        h.assertTrue(entry.get().value().category().is(Identifier.fromNamespaceAndPath(TK, TK)), "It sits in Thaumic Tinkerer's book");
        var parents = entry.get().value().parents().stream().map(ResearchParent::id).toList();
        h.assertTrue(parents.contains(Identifier.fromNamespaceAndPath(TK, "ichor_tools")) && parents.contains(tb("revolver_frames_ichorium")),
                "It follows Ichor Tools and the Ichorium Frame, has " + parents);
        h.assertTrue(entries.get(ResourceKey.create(IResearchEntry.REGISTRY_KEY, tb("revolver_frames_ichorium"))).isPresent(), "The frame's research loads");
        h.succeed();
    }

    /**
     * A plain right-click cycles the mode and fires nothing; a sneaking right-click takes the jar path and neither fires
     * nor cycles (a fake player may open no screen, so the check is that nothing else happens); the attack key's packet
     * fires once per delay and costs a shot; a plain revolver still fires on right-click.
     */
    private static void modeSwitch(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = shooter(h, "checks_awaken");
        ItemStack gun = awakened(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        AABB area = h.getBounds().inflate(32);
        int before = level.getEntitiesOfClass(RevolverBullet.class, area, b -> b.getOwner() == player).size();
        player.setShiftKeyDown(false);
        for (int expect : new int[] {1, 2, 0}) {
            InteractionResult r = gun.getItem().use(level, player, InteractionHand.MAIN_HAND);
            h.assertTrue(r.consumesAction() && AwakenedRevolverItem.mode(gun) == expect, "A right-click moves the mode to " + expect
                    + ", is " + AwakenedRevolverItem.mode(gun));
        }
        h.assertTrue(gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == 3 && level.getEntitiesOfClass(RevolverBullet.class, area, b -> b.getOwner() == player).size() == before,
                "Changing the mode fires nothing");
        h.assertTrue(!(player.containerMenu instanceof AmmoJarMenu), "Changing the mode opens no jars");
        player.setShiftKeyDown(true);
        InteractionResult jars = gun.getItem().use(level, player, InteractionHand.MAIN_HAND);
        h.assertTrue(jars.consumesAction() && AwakenedRevolverItem.mode(gun) == 0, "A sneaking right-click leaves the mode");
        h.assertTrue(gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == 3 && level.getEntitiesOfClass(RevolverBullet.class, area, b -> b.getOwner() == player).size() == before,
                "A sneaking right-click fires nothing");
        if (player.containerMenu instanceof AmmoJarMenu) player.closeContainer();
        player.setShiftKeyDown(false);

        gun.set(TBRevolver.AWAKENED_MODE.get(), 2);
        InteractionResult r = AwakenedRevolverItem.attackFire(player);
        h.assertTrue(r.consumesAction() && gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == 2, "The attack key's packet fires and costs a shot");
        var shots = level.getEntitiesOfClass(RevolverBullet.class, area, b -> b.getOwner() == player);
        h.assertTrue(shots.size() == before + 1 && shots.stream().anyMatch(b -> b.mode() == 2), "The shot carries the gun's mode");
        h.assertTrue(AwakenedRevolverItem.mode(gun) == 2, "Firing leaves the mode");
        h.assertTrue(GunCooldown.cooling(gun, h.getLevel()), "Firing starts the frame's delay");
        InteractionResult again = AwakenedRevolverItem.attackFire(player);
        h.assertTrue(!again.consumesAction() && gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == 2
                && level.getEntitiesOfClass(RevolverBullet.class, area, b -> b.getOwner() == player).size() == before + 1, "A second packet inside the delay fires nothing");
        shots.forEach(Entity::discard);

        ItemStack plain = smith(h, "ichorium", TBRevolver.REVOLVER.get());
        plain.set(TBRevolver.SHOTS.get(), 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, plain);
        h.assertTrue(AwakenedRevolverItem.attackFire(player) == InteractionResult.PASS && plain.getOrDefault(TBRevolver.SHOTS.get(), 0) == 3,
                "The attack packet does nothing with a plain revolver");
        InteractionResult fired = plain.getItem().use(level, player, InteractionHand.MAIN_HAND);
        var plainShots = level.getEntitiesOfClass(RevolverBullet.class, area, b -> b.getOwner() == player);
        h.assertTrue(fired.consumesAction() && plain.getOrDefault(TBRevolver.SHOTS.get(), 0) == 2 && plainShots.size() == before + 1,
                "A plain revolver still fires on right-click");
        plainShots.forEach(Entity::discard);
        leave(h, player);
        h.succeed();
    }

    /** Titan: once a kind of mob is hit, later hits on that kind ignore armour and take at least 15% of its health. */
    private static void titan(GameTestHelper h) {
        ServerPlayer player = shooter(h, "checks_titan");
        player.setItemInHand(InteractionHand.MAIN_HAND, awakened(0));
        var first = tough(h, EntityType.IRON_GOLEM, 8.5, 2.0, 100.0, 20.0);
        var big = tough(h, EntityType.IRON_GOLEM, 8.5, 4.5, 1000.0, 20.0);
        var small = tough(h, EntityType.IRON_GOLEM, 8.5, 7.0, 100.0, 20.0);
        var other = tough(h, EntityType.HUSK, 14.5, 4.5, 1000.0, 0.0);
        h.startSequence().thenExecuteAfter(1, () -> fire(h, player, player.getMainHandItem(), new Vec3(3.5, 1.2, 2.0), centre(h, first)))
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(lost(first) > 1.0F && lost(first) < 25.0F, "The first hit on a golem is cut by its armour, did " + lost(first));
                    h.assertTrue(Identifier.withDefaultNamespace("iron_golem").equals(player.getMainHandItem().get(TBRevolver.TITAN_FAMILY.get())),
                            "The gun remembers the golem");
                    fire(h, player, player.getMainHandItem(), new Vec3(3.5, 1.2, 4.5), centre(h, big));
                })
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(lost(big) >= 149.9F, "A later hit on a 1000-health golem takes at least 15%, did " + lost(big));
                    fire(h, player, player.getMainHandItem(), new Vec3(3.5, 1.2, 7.0), centre(h, small));
                })
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(Math.abs(lost(small) - 26.0F) < 0.01F, "A later hit on a golem ignores its armour (26), did " + lost(small));
                    big.discard();
                    fire(h, player, player.getMainHandItem(), new Vec3(3.5, 1.2, 4.5), centre(h, other));
                })
                .thenExecuteAfter(20, () -> {
                    h.assertTrue(lost(other) > 1.0F && lost(other) < 149.0F, "Another kind of mob gets no floor, took " + lost(other));
                    h.assertTrue(Identifier.withDefaultNamespace("husk").equals(player.getMainHandItem().get(TBRevolver.TITAN_FAMILY.get())),
                            "The gun now remembers the husk");
                    leave(h, player);
                }).thenSucceed();
    }

    /** Tunnel: a shot bores through up to four blocks and hits what is behind; a fifth block stops it. */
    private static void tunnel(GameTestHelper h, int thick) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = shooter(h, "checks_tunnel_" + thick);
        ItemStack gun = awakened(1);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        for (int x = 6; x < 6 + thick; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z = 1; z < 8; z++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
            }
        }
        var behind = mob(h, EntityType.HUSK, 15.5, 4.5);
        h.startSequence().thenExecuteAfter(1, () -> fire(h, player, gun, new Vec3(2.5, 1.5, 4.5), new Vec3(15.5, 1.5, 4.5)))
                .thenExecuteAfter(25, () -> {
                    int bored = 0;
                    for (int x = 6; x < 6 + thick; x++) if (h.getBlockState(new BlockPos(x, 1, 4)).isAir()) bored++;
                    if (thick <= 4) {
                        h.assertTrue(bored == thick, "The Tunnel shot bores all " + thick + " blocks, bored " + bored);
                        h.assertTrue(hurt(behind), "The Tunnel shot hits what is behind the wall");
                    } else {
                        h.assertTrue(bored == 4, "The Tunnel shot bores 4 blocks and no more, bored " + bored);
                        h.assertTrue(!h.getBlockState(new BlockPos(10, 1, 4)).isAir(), "The fifth block stays");
                        h.assertTrue(!hurt(behind), "Nothing comes through a 5-block wall");
                    }
                    h.assertTrue(h.getBlockState(new BlockPos(6, 2, 4)).is(Blocks.STONE) && h.getBlockState(new BlockPos(6, 1, 3)).is(Blocks.STONE),
                            "Only the blocks in the shot's path break");
                    leave(h, player);
                }).thenSucceed();
    }

    /** Storm shots fired at one group in {@code storm}, each after the last one's invulnerability is over. */
    private static final int STORM_SHOTS = 4;

    /**
     * Storm: each hit arcs on to the two nearest other enemies, not a third, for 60% of the shot. Mobs with no armour and
     * fixed health take {@code STORM_SHOTS} shots, and every target's total loss must match the shot count exactly, so a
     * repeated hit, an arc that arcs again, a damage multiplier or a hit lost to invulnerability all fail it.
     */
    private static void storm(GameTestHelper h) {
        ServerPlayer player = shooter(h, "checks_storm");
        ItemStack gun = awakened(2);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        var target = tough(h, EntityType.HUSK, 8.5, 4.5, 500.0, 0.0);
        var left = tough(h, EntityType.HUSK, 8.5, 6.5, 500.0, 0.0);
        var right = tough(h, EntityType.HUSK, 8.5, 2.5, 500.0, 0.0);
        var third = tough(h, EntityType.HUSK, 11.5, 7.5, 500.0, 0.0);
        RevolverBullet[] fired = new RevolverBullet[STORM_SHOTS];
        var seq = h.startSequence();
        for (int i = 0; i < STORM_SHOTS; i++) {
            final int n = i + 1;
            seq.thenExecuteAfter(i == 0 ? 1 : 15, () -> {
                        var bullet = fire(h, player, gun, new Vec3(3.5, 1.0, 4.5), centre(h, target));
                        fired[n - 1] = bullet;
                        h.assertTrue(bullet.boost() == 1.0F && bullet.mode() == RevolverBullet.STORM, "Shot " + n + " is a plain Storm shot");
                    })
                    .thenExecuteAfter(10, () -> {
                        h.assertTrue(fired[n - 1].isRemoved(), "Shot " + n + " is gone after its hit");
                        stormLosses(h, target, left, right, third, n);
                    });
        }
        // Long enough after the last shot for any late or repeated damage to show.
        seq.thenExecuteAfter(30, () -> {
            stormLosses(h, target, left, right, third, STORM_SHOTS);
            leave(h, player);
        }).thenSucceed();
    }

    /** The shot does 26 to the target and each of the two arcs 60% of that; the third enemy takes nothing. */
    private static void stormLosses(GameTestHelper h, LivingEntity target, LivingEntity left, LivingEntity right, LivingEntity third, int shots) {
        float shot = 26.0F;
        stormLoss(h, target, "The target", shot * shots, shots);
        stormLoss(h, left, "The left arc target", shot * 0.6F * shots, shots);
        stormLoss(h, right, "The right arc target", shot * 0.6F * shots, shots);
        stormLoss(h, third, "The third enemy", 0.0F, shots);
    }

    private static void stormLoss(GameTestHelper h, LivingEntity e, String who, float expected, int shots) {
        h.assertTrue(e.isAlive() && Math.abs(lost(e) - expected) < 0.01F, who + " has lost " + expected + " after " + shots
                + " Storm shots, lost " + lost(e) + " (max health " + e.getMaxHealth() + ")");
    }

    // ---- Alchemium primal shots ----

    /** What each test husk row is: plain or primal shot, bare or armoured. */
    private static final double[] ROWS = {2.5, 4.0, 5.5, 7.0};

    /** The primal a reload of {@code path} gives, as a holder. */
    private static Holder<IAspect> aspect(ServerLevel level, String path) {
        Holder<IAspect> a = Aspects.resolve(level, ResourceKey.create(IAspect.REGISTRY_KEY, Identifier.fromNamespaceAndPath("thaumaturge", path)));
        if (a == null) throw new IllegalStateException("No aspect thaumaturge:" + path);
        return a;
    }

    /** An Alchemium revolver reloaded through its jar slot from a jar of {@code aspect}. */
    private static ItemStack reloadedFrom(GameTestHelper h, Player player, Holder<IAspect> aspect) {
        ServerLevel level = h.getLevel();
        ItemStack alchemium = smith(h, "alchemium", TBRevolver.REVOLVER.get());
        int need = RevolverItem.reload(alchemium, level.registryAccess()).aversio();
        List<InteractionResult> results = new ArrayList<>();
        ItemStack gun = pull(level, player, loaded(alchemium, jarOf(aspect, need * PRIMAL_POINTS * 2 + 3)), results);
        h.assertTrue(results.get(0).consumesAction() && gun.getOrDefault(TBRevolver.SHOTS.get(), 0) > 0,
                "Alchemium reloads from " + aspect.getRegisteredName());
        return gun;
    }

    private static boolean marked(LivingEntity e, Identifier effect) {
        return e.hasEffect(BuiltInRegistries.MOB_EFFECT.get(effect).orElseThrow());
    }

    private static int amplifier(LivingEntity e, Identifier effect) {
        var now = e.getEffect(BuiltInRegistries.MOB_EFFECT.get(effect).orElseThrow());
        return now == null ? -1 : now.getAmplifier();
    }

    /** A shot from plain Aversio leaves no fire, no slowness and no cracked armour. */
    private static void unmarked(GameTestHelper h, LivingEntity e, String who) {
        h.assertTrue(e.getRemainingFireTicks() <= 0, who + " is not set alight");
        h.assertTrue(!marked(e, Identifier.withDefaultNamespace("slowness")), who + " is not slowed");
        h.assertTrue(!marked(e, tb("cracked_armor")), who + " has no cracked armour");
    }

    /**
     * Alchemium: a shot loaded from a jar of {@code primal} against one loaded from plain Aversio, each fired at a bare husk
     * and an armoured one. The primal shot does its primal's thing, the plain one none of it, and only Ordo changes damage.
     */
    private static void primalShot(GameTestHelper h, String primal) {
        ServerLevel level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack charged = reloadedFrom(h, player, aspect(level, primal));
        h.assertTrue(primal(charged) != null && primal(charged).getPath().equals(primal),
                "A reload from " + primal + " notes " + primal + ", noted " + primal(charged));
        ItemStack plain = reloadedFrom(h, player, Aspects.resolve(level, TTAspects.AVERSIO));
        h.assertTrue(primal(plain) == null, "A reload from plain Aversio notes no primal");
        // Rows: plain bare, primal bare, plain armoured, primal armoured.
        List<Mob> husks = new ArrayList<>();
        for (int i = 0; i < ROWS.length; i++) husks.add(tough(h, EntityType.HUSK, 8.5, ROWS[i], 500.0, i < 2 ? 0.0 : 2.0));
        Vec3[] moved = new Vec3[ROWS.length];
        h.startSequence()
                .thenExecuteAfter(1, () -> {
                    for (int i = 0; i < ROWS.length; i++) {
                        fire(h, player, i % 2 == 0 ? plain : charged, new Vec3(3.5, 1.0, ROWS[i]), centre(h, husks.get(i)));
                    }
                })
                .thenWaitUntil(() -> {
                    for (Mob m : husks) h.assertTrue(hurt(m), "Every husk is hit");
                    for (int i = 0; i < ROWS.length; i++) moved[i] = husks.get(i).getDeltaMovement();
                })
                .thenExecute(() -> {
                    String[] who = {"The bare husk shot with plain Aversio", "The bare husk shot with " + primal,
                            "The armoured husk shot with plain Aversio", "The armoured husk shot with " + primal};
                    unmarked(h, husks.get(0), who[0]);
                    unmarked(h, husks.get(2), who[2]);
                    float bare = lost(husks.get(0));
                    float armoured = lost(husks.get(2));
                    float frameDamage = RevolverItem.frame(plain, level.registryAccess()).damage();
                    h.assertTrue(Math.abs(bare - frameDamage) < 0.01F, who[0] + " loses the frame's " + frameDamage + ", lost " + bare);
                    float bareMul = 1.0F;
                    float armouredMul = primal.equals("ordo") ? 1.25F : 1.0F;
                    h.assertTrue(Math.abs(lost(husks.get(1)) - bare * bareMul) < 0.01F, who[1] + " loses " + bare * bareMul + ", lost " + lost(husks.get(1)));
                    h.assertTrue(Math.abs(lost(husks.get(3)) - armoured * armouredMul) < 0.01F,
                            who[3] + " loses " + armoured * armouredMul + ", lost " + lost(husks.get(3)));
                    for (int i = 1; i < ROWS.length; i += 2) {
                        LivingEntity e = husks.get(i);
                        Vec3 extra = moved[i].subtract(moved[i - 1]);
                        h.assertTrue(primal.equals("ignis") == e.getRemainingFireTicks() > 0, who[i] + (primal.equals("ignis") ? " burns" : " does not burn"));
                        h.assertTrue(primal.equals("aqua") == extra.x > 0.5, who[i] + (primal.equals("aqua") ? " is knocked back" : " is not knocked back")
                                + " (" + extra.x + " more than the plain shot)");
                        h.assertTrue(primal.equals("aer") == extra.y > 0.3, who[i] + (primal.equals("aer") ? " is thrown up" : " is not thrown up")
                                + " (" + extra.y + " more than the plain shot)");
                        int slow = amplifier(e, Identifier.withDefaultNamespace("slowness"));
                        h.assertTrue(primal.equals("terra") ? slow == 1 : slow == -1, who[i] + (primal.equals("terra") ? " has Slowness II" : " is not slowed")
                                + ", has level " + (slow + 1));
                        int crack = amplifier(e, tb("cracked_armor"));
                        h.assertTrue(primal.equals("perditio") ? crack == 0 : crack == -1, who[i]
                                + (primal.equals("perditio") ? " has one stack of Cracked Armor" : " has no cracked armour") + ", has " + (crack + 1));
                    }
                })
                .thenSucceed();
    }

    /**
     * Alchemium: a gun that last reloaded from Ignis and then from plain Aversio forgets the Ignis, and its shots carry
     * nothing: no fire, push, slowness or cracked armour, and the frame's own damage.
     */
    private static void plainAversio(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack gun = reloadedFrom(h, player, aspect(level, "ignis"));
        h.assertTrue(primal(gun) != null && primal(gun).getPath().equals("ignis"), "A reload from Ignis notes Ignis");
        gun.set(TBRevolver.SHOTS.get(), 0);
        Holder<IAspect> aversio = Aspects.resolve(level, TTAspects.AVERSIO);
        int need = RevolverItem.reload(gun, level.registryAccess()).aversio();
        List<InteractionResult> results = new ArrayList<>();
        gun.set(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.fromItems(List.of(jarOf(aversio, need * 2), ItemStack.EMPTY, ItemStack.EMPTY)));
        ItemStack plain = pull(level, player, gun, results);
        h.assertTrue(plain.getOrDefault(TBRevolver.SHOTS.get(), 0) > 0, "The gun reloads from plain Aversio");
        h.assertTrue(primal(plain) == null, "A reload from plain Aversio clears the noted primal, has " + primal(plain));
        var bare = tough(h, EntityType.HUSK, 8.5, 3.5, 500.0, 0.0);
        var armoured = tough(h, EntityType.HUSK, 8.5, 6.5, 500.0, 2.0);
        float frameDamage = RevolverItem.frame(plain, level.registryAccess()).damage();
        h.startSequence()
                .thenExecuteAfter(1, () -> {
                    fire(h, player, plain, new Vec3(3.5, 1.0, 3.5), centre(h, bare));
                    fire(h, player, plain, new Vec3(3.5, 1.0, 6.5), centre(h, armoured));
                })
                .thenWaitUntil(() -> h.assertTrue(hurt(bare) && hurt(armoured), "Both husks are hit"))
                .thenExecuteAfter(4, () -> {
                    unmarked(h, bare, "The bare husk");
                    unmarked(h, armoured, "The armoured husk");
                    h.assertTrue(Math.abs(lost(bare) - frameDamage) < 0.01F, "The bare husk loses the frame's " + frameDamage + ", lost " + lost(bare));
                    h.assertTrue(lost(armoured) <= lost(bare) + 0.01F, "Armour gets no extra damage from a plain shot (" + lost(armoured) + " against " + lost(bare) + ")");
                })
                .thenSucceed();
    }

    // ---- RF frames (Fieldframe Arcana) ----

    /** A revolver with the {@code frame} RF frame and a battery holding {@code rf}. */
    private static ItemStack charged(GameTestHelper h, String frame, int rf) {
        ItemStack gun = smith(h, frame, TBRevolver.REVOLVER.get());
        gun.set(TBRevolver.ENERGY.get(), rf);
        return gun;
    }

    /** The shots {@code shooter} fired since {@code seen} was filled, each one once; other tests' shots are left out. */
    private static List<RevolverBullet> newShots(GameTestHelper h, Player shooter, java.util.Set<Integer> seen) {
        return h.getLevel().getEntitiesOfClass(RevolverBullet.class, h.getBounds().inflate(32), b -> b.getOwner() == shooter).stream()
                .filter(b -> seen.add(b.getId())).toList();
    }

    /**
     * Dynamo: with RF, the battery pays half of each reload's Aversio at 400 RF a point, so four reloads take half the
     * Aversio they would. With an empty battery the jar pays it all. Any RF charger can fill the battery; nothing can
     * take RF back out.
     */
    private static void dynamo(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        Holder<IAspect> aversio = Aspects.resolve(level, TTAspects.AVERSIO);
        int full = 40000;
        ItemStack gun = loaded(charged(h, "dynamo", full), jarOf(aversio, 10));
        RevolverUpgrade.Dynamo d = RevolverItem.rf(gun, level.registryAccess()).flatMap(RevolverUpgrade.Rf::dynamo).orElseThrow();
        h.assertTrue(d.share() == 0.5F && d.rfPerPoint() == 400, "The Dynamo Frame's numbers come from its data, " + d);
        int need = RevolverItem.reload(gun, level.registryAccess()).aversio();
        int rfEach = (int) Math.ceil(need * d.share() * d.rfPerPoint() - 1.0E-4);
        List<InteractionResult> results = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            gun = pull(level, player, gun, results);
            h.assertTrue(results.get(i).consumesAction() && gun.getOrDefault(TBRevolver.SHOTS.get(), 0) > 0, "Dynamo reload " + (i + 1) + " loads the gun");
            gun.set(TBRevolver.SHOTS.get(), 0);
        }
        h.assertTrue(held(gun, aversio) == 10 - 2 * need, "Four reloads with RF take " + 2 * need + " Aversio, jar has " + held(gun, aversio));
        h.assertTrue(RevolverItem.energy(gun) == full - 4 * rfEach, "Four reloads take " + 4 * rfEach + " RF, battery has " + RevolverItem.energy(gun));
        gun.set(TBRevolver.ENERGY.get(), 0);
        for (int i = 0; i < 2; i++) {
            int before = held(gun, aversio);
            gun = pull(level, player, gun, results);
            h.assertTrue(gun.getOrDefault(TBRevolver.SHOTS.get(), 0) > 0, "With no RF the Dynamo gun still reloads");
            h.assertTrue(held(gun, aversio) == before - need, "With no RF the jar pays all " + need + " Aversio, took " + (before - held(gun, aversio)));
            h.assertTrue(RevolverItem.energy(gun) == 0, "The empty battery stays empty");
            gun.set(TBRevolver.SHOTS.get(), 0);
        }
        // Any RF charger fills it through the item energy capability.
        var battery = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(gun).getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM);
        h.assertTrue(battery != null && battery.getCapacityAsLong() == full, "The Dynamo gun has an RF battery of " + full);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            h.assertTrue(battery.insert(5000, tx) == 1000, "A charger puts in up to 1000 RF a tick");
            h.assertTrue(battery.extract(1000, tx) == 0, "Nothing takes RF out of the gun");
            tx.commit();
        }
        h.assertTrue(RevolverItem.energy(gun) == 1000, "The charge is kept on the gun, has " + RevolverItem.energy(gun));
        h.assertTrue(net.neoforged.neoforge.transfer.access.ItemAccess.forStack(new ItemStack(TBRevolver.REVOLVER.get()))
                .getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) == null, "A plain revolver has no battery");
        h.succeed();
    }

    /**
     * Capacitor: with RF, using the gun starts a charge, and letting go after a full charge fires one shot for double
     * damage and 2,000 RF. With no RF, using it fires a plain shot at once.
     */
    private static void capacitor(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = shooter(h, "checks_capacitor");
        ItemStack gun = charged(h, "capacitor", 5000);
        RevolverUpgrade.Capacitor c = RevolverItem.rf(gun, level.registryAccess()).flatMap(RevolverUpgrade.Rf::capacitor).orElseThrow();
        float damage = RevolverItem.frame(gun, level.registryAccess()).damage();
        gun.set(TBRevolver.SHOTS.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        var husk = tough(h, EntityType.HUSK, 8.5, 4.5, 500.0, 0.0);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        newShots(h, player, seen);
        h.startSequence().thenExecuteAfter(1, () -> {
                    InteractionResult r = gun.getItem().use(level, player, InteractionHand.MAIN_HAND);
                    h.assertTrue(r.consumesAction() && player.isUsingItem(), "With RF, using the Capacitor gun starts a charge");
                    h.assertTrue(newShots(h, player, seen).isEmpty(), "Starting the charge fires nothing");
                    player.stopUsingItem();
                    RevolverItem.releaseCharged(level, player, InteractionHand.MAIN_HAND, c.chargeTicks());
                    var shot = newShots(h, player, seen);
                    h.assertTrue(shot.size() == 1 && Math.abs(shot.get(0).boost() - c.maxMultiplier()) < 1.0E-4F,
                            "A full charge fires one shot at " + c.maxMultiplier() + " times the damage");
                    h.assertTrue(RevolverItem.energy(gun) == 5000 - c.rf(), "A full charge takes " + c.rf() + " RF, battery has " + RevolverItem.energy(gun));
                    h.assertTrue(gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == 1, "The charged shot uses one round");
                })
                .thenExecuteAfter(15, () -> h.assertTrue(Math.abs(lost(husk) - damage * c.maxMultiplier()) < 0.01F,
                        "The charged shot does " + damage * c.maxMultiplier() + ", did " + lost(husk)))
                .thenExecuteAfter(15, () -> {
                    gun.set(TBRevolver.ENERGY.get(), 0);
                    GunCooldown.clear(gun);
                    InteractionResult r = gun.getItem().use(level, player, InteractionHand.MAIN_HAND);
                    h.assertTrue(r.consumesAction() && !player.isUsingItem(), "With no RF, the Capacitor gun fires at once");
                    var shot = newShots(h, player, seen);
                    h.assertTrue(shot.size() == 1 && shot.get(0).boost() == 1.0F, "That shot gets no bonus");
                    h.assertTrue(gun.getOrDefault(TBRevolver.SHOTS.get(), 0) == 0, "It uses one round");
                })
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(Math.abs(lost(husk) - damage * (c.maxMultiplier() + 1.0F)) < 0.01F,
                            "The plain shot does " + damage + " more, lost " + lost(husk));
                    leave(h, player);
                }).thenSucceed();
    }

    /**
     * Arc: with RF, each shot takes 200 RF and its hit arcs to the nearest other enemy for 60% of the damage. With no RF
     * the shot still fires and hits but does not arc.
     */
    private static void arc(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = shooter(h, "checks_arc");
        ItemStack gun = charged(h, "arc", 1000);
        RevolverUpgrade.Arc a = RevolverItem.rf(gun, level.registryAccess()).flatMap(RevolverUpgrade.Rf::arc).orElseThrow();
        float damage = RevolverItem.frame(gun, level.registryAccess()).damage();
        gun.set(TBRevolver.SHOTS.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, gun);
        var target = tough(h, EntityType.HUSK, 8.5, 4.5, 500.0, 0.0);
        var side = tough(h, EntityType.HUSK, 8.5, 6.5, 500.0, 0.0);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        newShots(h, player, seen);
        h.startSequence().thenExecuteAfter(1, () -> {
                    h.assertTrue(gun.getItem().use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "The Arc gun fires");
                    var shot = newShots(h, player, seen);
                    h.assertTrue(shot.size() == 1 && shot.get(0).arced(), "With RF the shot arcs");
                    h.assertTrue(RevolverItem.energy(gun) == 1000 - a.rf(), "The shot takes " + a.rf() + " RF, battery has " + RevolverItem.energy(gun));
                })
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(Math.abs(lost(target) - damage) < 0.01F, "The target takes " + damage + ", took " + lost(target));
                    h.assertTrue(Math.abs(lost(side) - damage * a.damage()) < 0.01F, "The arc does " + damage * a.damage() + ", did " + lost(side));
                })
                .thenExecuteAfter(15, () -> {
                    gun.set(TBRevolver.ENERGY.get(), 0);
                    GunCooldown.clear(gun);
                    h.assertTrue(gun.getItem().use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "With no RF the Arc gun still fires");
                    var shot = newShots(h, player, seen);
                    h.assertTrue(shot.size() == 1 && !shot.get(0).arced(), "With no RF the shot does not arc");
                })
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(Math.abs(lost(target) - 2 * damage) < 0.01F, "The second shot hits for " + damage + ", total " + lost(target));
                    h.assertTrue(Math.abs(lost(side) - damage * a.damage()) < 0.01F, "No second arc, the side husk lost " + lost(side));
                    leave(h, player);
                }).thenSucceed();
    }

    private static Identifier tb(String path) {
        return Identifier.fromNamespaceAndPath(TB, path);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VerificationChecks.ID, path);
    }
}
