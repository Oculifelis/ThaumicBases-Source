package com.oculifelis.checks.thaumaturgicbases;

import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.thaumaturgicbases.TBConfig;
import com.thaumaturgicbases.revolver.GunHooks;
import com.thaumaturgicbases.revolver.TBRevolver;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Iron's Arms 'n' Artifice checks. {@code iaa_gating} always runs: the compat registers and loads exactly when IAA is
 * loaded and its switch is on. The rest pass at once without IAA or with the switch off. They reach
 * {@link IaaLiveChecks}, which holds every IAA type, only when IAA is on, so a run without IAA never loads it.
 */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class IaaChecks {
    static final String IAA = "irons_artifice";
    private static final String TB = "thaumaturgicbases";
    private static boolean logged;

    private IaaChecks() {
    }

    static boolean active() {
        return ModList.get().isLoaded(IAA) && TBConfig.compatIronsArtifice();
    }

    /** Runs {@code check} with IAA on; passes at once otherwise. */
    private static void live(GameTestHelper h, Consumer<GameTestHelper> check) {
        if (!logged) {
            logged = true;
            VerificationChecks.LOG.info("CHECKS irons_artifice: loaded {}, switch {}, live checks {}", ModList.get().isLoaded(IAA),
                    TBConfig.compatIronsArtifice(), active() ? "run" : "skipped");
        }
        if (active()) check.accept(h);
        else h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void iaa_gating(GameTestHelper h) {
        live(h, x -> {
        });
        assertGating(h);
        h.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void iaa_mapping_selftest(GameTestHelper h) {
        live(h, x -> IaaLiveChecks.mappingSelfTest(x));
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void iaa_fit_modifier(GameTestHelper h) {
        live(h, x -> IaaLiveChecks.fitModifier(x));
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void iaa_slots_cap_and_remove(GameTestHelper h) {
        live(h, x -> IaaLiveChecks.slotsCapAndRemove(x));
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void iaa_bullet_reload(GameTestHelper h) {
        live(h, x -> IaaLiveChecks.bulletReload(x));
    }

    @GameTest(template = "arena", timeoutTicks = 20)
    public static void iaa_recipes_overridden(GameTestHelper h) {
        live(h, x -> IaaLiveChecks.recipesOverridden(x));
    }

    // Shoots a ravager, so it runs in a batch of its own, out of reach of every other test's mobs and shots.
    @GameTest(template = "gun_range", timeoutTicks = 60, batch = "iaa_poison_hit")
    public static void iaa_poison_hit(GameTestHelper h) {
        live(h, x -> IaaLiveChecks.poisonHit(x));
    }

    /** Everything the IAA support adds is there exactly when IAA is loaded and switched on. */
    static void assertGating(GameTestHelper h) {
        boolean on = active();
        var recipes = h.getLevel().getServer().getRecipeManager();
        h.assertTrue(GunHooks.installed() == on, "The IAA shot hooks are installed only with IAA on, installed " + GunHooks.installed());
        h.assertTrue(BuiltInRegistries.RECIPE_SERIALIZER.containsKey(tb("irons_artifice_modifier")) == on,
                "The modifier recipe serializer is registered only with IAA on");
        h.assertTrue(recipes.byKey(tb("irons_artifice_modifier")).isPresent() == on, "The modifier recipe loads only with IAA on");
        ItemStack revolver = new ItemStack(TBRevolver.REVOLVER.get());
        ItemStack musket = new ItemStack(TBRevolver.MUSKET.get());
        for (ResourceLocation tag : List.of(ResourceLocation.fromNamespaceAndPath(IAA, "guns"), ResourceLocation.fromNamespaceAndPath("fundamentum", "weapon/gun"))) {
            TagKey<Item> key = TagKey.create(Registries.ITEM, tag);
            h.assertTrue(revolver.is(key) == on && musket.is(key) == on, "The revolver and musket are in #" + tag + " only with IAA on");
        }
        h.assertTrue(!revolver.is(TagKey.create(Registries.ITEM, tb("revolver_bullets"))), "The revolver is no bullet");
        var infusion = recipes.byKey(tb("infusion/revolver"));
        h.assertTrue(infusion.isPresent() && infusion.get().value() instanceof InfusionRecipe, "The revolver infusion loads either way");
        InfusionRecipe recipe = (InfusionRecipe) infusion.get().value();
        h.assertTrue(recipe.components().get(1).test(new ItemStack(net.minecraft.world.item.Items.GUNPOWDER)), "Gunpowder still goes in the revolver");
        var blackpowder = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(IAA, "blackpowder"));
        if (blackpowder.isPresent()) {
            h.assertTrue(recipe.components().get(1).test(new ItemStack(blackpowder.get())) == on,
                    "IAA blackpowder goes in the revolver only with the switch on");
        }
        VerificationChecks.LOG.info("CHECKS irons_artifice gating: on {}", on);
    }

    private static ResourceLocation tb(String path) {
        return ResourceLocation.fromNamespaceAndPath(TB, path);
    }
}
