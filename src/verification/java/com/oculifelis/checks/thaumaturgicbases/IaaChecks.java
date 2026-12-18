package com.oculifelis.checks.thaumaturgicbases;

import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.thaumaturgicbases.TBConfig;
import com.thaumaturgicbases.revolver.GunHooks;
import com.thaumaturgicbases.revolver.TBRevolver;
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
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Iron's Arms 'n' Artifice checks. {@code iaa_gating} always runs: the compat registers and loads exactly when IAA is
 * loaded and its switch is on. The rest need IAA and the switch, and are registered only then. They call
 * {@link IaaLiveChecks}, which holds every IAA type, only through lambdas, so a run without IAA never loads it.
 */
final class IaaChecks {
    static final String IAA = "irons_artifice";
    private static final String TB = "thaumaturgicbases";
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, VerificationChecks.ID);

    private record Check(String name, Consumer<GameTestHelper> run, int ticks, String structure, boolean live) {
    }

    private static final List<Check> CHECKS = List.of(
            new Check("iaa_gating", IaaChecks::gating, 20, "arena", false),
            new Check("iaa_mapping_selftest", h -> IaaLiveChecks.mappingSelfTest(h), 20, "arena", true),
            new Check("iaa_fit_modifier", h -> IaaLiveChecks.fitModifier(h), 20, "arena", true),
            new Check("iaa_slots_cap_and_remove", h -> IaaLiveChecks.slotsCapAndRemove(h), 20, "arena", true),
            new Check("iaa_bullet_reload", h -> IaaLiveChecks.bulletReload(h), 20, "arena", true),
            new Check("iaa_recipes_overridden", h -> IaaLiveChecks.recipesOverridden(h), 20, "arena", true),
            new Check("iaa_shooter_attribute", h -> IaaLiveChecks.shooterAttribute(h), 20, "arena", true),
            new Check("iaa_poison_hit", h -> IaaLiveChecks.poisonHit(h), 60, "gun_range", true));

    static {
        for (Check c : CHECKS) FUNCTIONS.register(c.name, () -> c.run);
    }

    private IaaChecks() {
    }

    static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(IaaChecks::registerTests);
    }

    static boolean active() {
        return ModList.get().isLoaded(IAA) && TBConfig.compatIronsArtifice();
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("iaa"), new TestEnvironmentDefinition.AllOf(List.of()));
        boolean live = active();
        VerificationChecks.LOG.info("CHECKS irons_artifice: loaded {}, switch {}, live checks {}", ModList.get().isLoaded(IAA),
                TBConfig.compatIronsArtifice(), live ? "registered" : "skipped");
        for (Check c : CHECKS) {
            if (c.live && !live) continue;
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(c.name));
            Holder<TestEnvironmentDefinition<?>> env = c.structure.equals("gun_range")
                    ? event.registerEnvironment(id("iaa_" + c.name), new TestEnvironmentDefinition.AllOf(List.of()))
                    : environment;
            event.registerTest(id(c.name), new FunctionGameTestInstance(function, new TestData<>(env, id(c.structure), c.ticks, 0, true)));
        }
    }

    private static void gating(GameTestHelper h) {
        assertGating(h);
        h.succeed();
    }

    /** Everything the IAA support adds is there exactly when IAA is loaded and switched on. Also run by gun_sets_gating. */
    static void assertGating(GameTestHelper h) {
        boolean on = active();
        var recipes = h.getLevel().getServer().getRecipeManager();
        h.assertTrue(GunHooks.installed() == on, "The IAA shot hooks are installed only with IAA on, installed " + GunHooks.installed());
        h.assertTrue(BuiltInRegistries.RECIPE_SERIALIZER.containsKey(tb("irons_artifice_modifier")) == on,
                "The modifier recipe serializer is registered only with IAA on");
        h.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, tb("irons_artifice_modifier"))).isPresent() == on,
                "The modifier recipe loads only with IAA on");
        ItemStack revolver = new ItemStack(TBRevolver.REVOLVER.get());
        ItemStack musket = new ItemStack(TBRevolver.MUSKET.get());
        for (Identifier tag : List.of(Identifier.fromNamespaceAndPath(IAA, "guns"), Identifier.fromNamespaceAndPath("fundamentum", "weapon/gun"))) {
            TagKey<Item> key = TagKey.create(Registries.ITEM, tag);
            h.assertTrue(revolver.is(key) == on && musket.is(key) == on, "The revolver and musket are in #" + tag + " only with IAA on");
        }
        h.assertTrue(revolver.is(TagKey.create(Registries.ITEM, tb("revolver_bullets"))) == false, "The revolver is no bullet");
        var infusion = recipes.byKey(ResourceKey.create(Registries.RECIPE, tb("infusion/revolver")));
        h.assertTrue(infusion.isPresent() && infusion.get().value() instanceof InfusionRecipe, "The revolver infusion loads either way");
        InfusionRecipe recipe = (InfusionRecipe) infusion.get().value();
        h.assertTrue(recipe.components().get(1).test(new ItemStack(net.minecraft.world.item.Items.GUNPOWDER)), "Gunpowder still goes in the revolver");
        var blackpowder = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(IAA, "blackpowder"));
        if (blackpowder.isPresent()) {
            h.assertTrue(recipe.components().get(1).test(new ItemStack(blackpowder.get())) == on,
                    "IAA blackpowder goes in the revolver only with the switch on");
        }
        VerificationChecks.LOG.info("CHECKS irons_artifice gating: on {}", on);
    }

    private static Identifier tb(String path) {
        return Identifier.fromNamespaceAndPath(TB, path);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VerificationChecks.ID, path);
    }
}
