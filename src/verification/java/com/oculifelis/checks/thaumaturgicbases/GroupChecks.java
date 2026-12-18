package com.oculifelis.checks.thaumaturgicbases;

import com.thaumaturgicbases.TBConfig;
import com.thaumaturgicbases.TBConfig.Feature;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * {@code config_groups}: each config group's entries, recipes and research are there exactly when its switch is on.
 * Runs in the ordinary check run (every group on) and in gameTestServerGroupsOff (every group off).
 */
final class GroupChecks {
    private static final String TB = "thaumaturgicbases";
    /** One entry, one recipe and one research of each group. */
    private record Probe(String entry, String recipe, String research) {
    }

    private static final Map<Feature, Probe> PROBES = Map.ofEntries(
            Map.entry(Feature.FLORA, new Probe("plax_seeds", null, "plax")),
            Map.entry(Feature.TOBACCO, new Probe("tobacco_leaves", null, null)),
            Map.entry(Feature.BLOODY_MESS, new Probe("iron_spike", null, "spikes")),
            Map.entry(Feature.BRACELETS, new Probe("casting_bracelet", null, "bracelets")),
            Map.entry(Feature.NODE_TOOLS, new Probe("node_manipulator", null, "node_manipulator")),
            Map.entry(Feature.REVOLVER, new Probe("revolver", null, "revolver")),
            Map.entry(Feature.CRYSTAL_BLOCKS, new Probe("crystal_lamp_air", null, "crystal_blocks")),
            Map.entry(Feature.THAUMINITE_GEAR, new Probe("thauminite_sword", null, null)),
            Map.entry(Feature.TOOLS, new Probe("void_shears", null, "void_tools")),
            Map.entry(Feature.UKULELES, new Probe("ukulele_knowledge", null, "ukulele_knowledge")),
            Map.entry(Feature.PYROFLUID, new Probe("pyrofluid_bucket", null, "pyrofluid")),
            Map.entry(Feature.ADVANCED_ALCHEMICAL_FURNACE, new Probe("advanced_alchemical_furnace", "arcane/advanced_alchemical_furnace", "advanced_alchemical_furnace")),
            Map.entry(Feature.CRYING_OBSIDIAN, new Probe("crying_obsidian", null, "crying_obsidian")),
            Map.entry(Feature.RELOCATORS, new Probe("relocator", null, "relocator")),
            Map.entry(Feature.ANVILS, new Probe("thaumic_anvil", null, "anvils")),
            Map.entry(Feature.FIRE_BOWLS, new Probe("brazier", null, "brazier")),
            Map.entry(Feature.ENTITY_DECONSTRUCTOR, new Probe("entity_deconstructor", null, "entity_deconstructor")),
            Map.entry(Feature.OVERCHANTER, new Probe("overchanter", null, "overchanter")));

    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, VerificationChecks.ID);

    static {
        FUNCTIONS.register("config_groups", () -> GroupChecks::groups);
    }

    private GroupChecks() {
    }

    static void register(IEventBus bus) {
        FUNCTIONS.register(bus);
        bus.addListener(GroupChecks::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(id("groups"), new TestEnvironmentDefinition.AllOf(List.of()));
        event.registerTest(id("config_groups"), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id("config_groups")),
                new TestData<>(env, id("arena"), 20, 0, true)));
    }

    private static void groups(GameTestHelper h) {
        var level = h.getLevel();
        var recipes = level.getServer().getRecipeManager();
        var research = level.registryAccess().lookup(ResourceKey.<Object>createRegistryKey(Identifier.fromNamespaceAndPath("thaumaturge", "research_entry")));
        h.assertTrue(research.isPresent(), "Thaumaturge research registry is there");
        h.assertTrue(BuiltInRegistries.ITEM.containsKey(tb("thauminite_ingot")), "Core thauminite ingot always registers");
        h.assertTrue(research.get().containsKey(tb("thauminite")), "Core thauminite research always loads");
        int off = 0;
        for (Feature f : Feature.values()) {
            Probe p = PROBES.get(f);
            h.assertTrue(p != null, "Probe for group " + f.getSerializedName());
            boolean on = TBConfig.enabled(f);
            if (!on) off++;
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(tb(p.entry)) == on, p.entry + (on ? " registered" : " not registered") + " with " + f.getSerializedName() + (on ? " on" : " off"));
            if (p.recipe != null) {
                h.assertTrue(recipes.byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, tb(p.recipe))).isPresent() == on,
                        "Recipe " + p.recipe + " follows " + f.getSerializedName());
            }
            if (p.research != null) {
                h.assertTrue(research.get().containsKey(tb(p.research)) == on, "Research " + p.research + " follows " + f.getSerializedName());
            }
        }
        VerificationChecks.LOG.info("config_groups: {} of {} groups off", off, Feature.values().length);
        h.succeed();
    }

    private static Identifier tb(String path) {
        return Identifier.fromNamespaceAndPath(TB, path);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(VerificationChecks.ID, path);
    }
}
