package com.thaumaturgicbases;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Map;
import net.minecraft.util.StringRepresentable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * TB's enable* switches (TBConfig), one per feature family, machine and compat module. A switched-off group registers
 * none of its blocks, items, block entities, menus or entities, and its data (recipes, loot, research, tags, data maps,
 * worldgen) drops out through the {@code thaumaturgicbases:feature} condition. Worlds that hold blocks or items from a
 * group lose them when it is switched off. Server and client must use the same switches.
 */
public final class TBConfig {
    private static final String FEATURES = "features";
    private static final String MACHINES = "machines";

    public enum Feature implements StringRepresentable {
        FLORA(FEATURES, "Thaumaturgic Bases plants, crops, saplings, trees, logs and leaves"),
        TOBACCO(FEATURES, "tobacco, pipes and the mortar and pestle"),
        BLOODY_MESS(FEATURES, "spikes, bloody cloth and bloody robes"),
        BRACELETS(FEATURES, "casting bracelets and their caps and rods"),
        NODE_TOOLS(FEATURES, "node manipulator, node foci and node linker"),
        REVOLVER(FEATURES, "the revolver, musket, frames, upgrades and ammo jars"),
        CRYSTAL_BLOCKS(FEATURES, "crystal blocks, crystal slabs and crystal lamps"),
        THAUMINITE_GEAR(FEATURES, "thauminite tools, spear, shears and armor"),
        TOOLS(FEATURES, "void flint and steel, void shears, void metal spear, Herobrine's scythe and the crimson lancet"),
        UKULELES(FEATURES, "the magical ukuleles"),
        PYROFLUID(FEATURES, "pyrofluid and the pyrofluid bucket"),
        ADVANCED_ALCHEMICAL_FURNACE(MACHINES, "the advanced alchemical furnace"),
        CRYING_OBSIDIAN(MACHINES, "crying obsidian (the spawn point block)"),
        RELOCATORS(MACHINES, "the relocator and inverse relocator"),
        ANVILS(MACHINES, "the thaumic anvil and void anvil"),
        FIRE_BOWLS(MACHINES, "the campfire and brazier"),
        ENTITY_DECONSTRUCTOR(MACHINES, "the entity deconstructor"),
        OVERCHANTER(MACHINES, "the overchanter");

        public static final Codec<Feature> CODEC = StringRepresentable.fromEnum(Feature::values);
        private final String section;
        private final String what;

        Feature(String section, String what) {
            this.section = section;
            this.what = what;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Optional support for other mods; each loads only when its mod is present and its switch is on. */
    public enum Compat {
        CASTERS_GAUNTLET("Caster's Gauntlet thauminite finger caps and focus setting"),
        PRIMAL_ARTIFICE("Primal Artifice revolver frames"),
        TAINTED_MAGIC("Tainted Magic revolver frames"),
        THAUMIC_TINKERER("Thaumic Tinkerer ichorium frame and awakened revolver"),
        FIELDFRAME_ARCANA("Fieldframe Arcana revolver frames"),
        IRONS_ARTIFICE("Iron's Arms 'n' Artifice modifiers, bullets and recipe ingredients for the revolver and musket"),
        JEI("JEI crafting stations for the furnace and anvils");

        private final String what;

        Compat(String what) {
            this.what = what;
        }

        String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final Map<Feature, ModConfigSpec.BooleanValue> ENABLED = new java.util.EnumMap<>(Feature.class);
    private static final Map<Compat, ModConfigSpec.BooleanValue> COMPAT = new java.util.EnumMap<>(Compat.class);
    static final ModConfigSpec SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        for (String section : List.of(FEATURES, MACHINES)) {
            b.comment("Switch off a Thaumaturgic Bases " + (section.equals(FEATURES) ? "feature" : "machine")
                    + ": its blocks and items are not registered and its recipes, loot and research disappear.",
                    "Worlds lose any of its blocks and items. Server and client must match.").push(section);
            for (Feature f : Feature.values()) {
                if (f.section.equals(section)) {
                    ENABLED.put(f, b.comment("Enable " + f.what).define("enable_" + f.getSerializedName(), true));
                }
            }
            b.pop();
        }
        b.comment("Support for other mods. A switched-off entry loads none of that mod's classes or data.").push("compat");
        for (Compat c : Compat.values()) {
            COMPAT.put(c, b.comment(c.what).define(c.key(), true));
        }
        b.pop();
        SPEC = b.build();
    }

    /** Which mouse button fires the guns, a per-player pick (see {@code revolver.GunButtons}). */
    public enum FireButton { LEFT, RIGHT }

    private static final ModConfigSpec.EnumValue<FireButton> FIRE_BUTTON;
    static final ModConfigSpec CLIENT_SPEC;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("guns");
        FIRE_BUTTON = b.comment("Mouse button that fires the revolver, musket and the other guns: LEFT (attack, never swings or mines",
                "with a gun) or RIGHT (use). Sneak-use still opens the ammo jars either way; the awakened revolver always fires with LEFT.")
                .defineEnum("fire_button", FireButton.LEFT);
        b.pop();
        CLIENT_SPEC = b.build();
    }

    /** Client side: whether this player fires guns with the attack key. */
    public static boolean leftFire() {
        return !CLIENT_SPEC.isLoaded() || FIRE_BUTTON.get() == FireButton.LEFT;
    }

    public static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, ThaumaturgicBases.MODID);

    /** {@code {"type": "thaumaturgicbases:feature", "feature": "flora"}} */
    public record FeatureCondition(Feature feature) implements ICondition {
        public static final MapCodec<FeatureCondition> CODEC = Feature.CODEC.fieldOf("feature").xmap(FeatureCondition::new, FeatureCondition::feature);

        @Override
        public boolean test(IContext context) {
            return enabled(feature);
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }

    /**
     * {@code {"type": "thaumaturgicbases:exists", "id": "thaumaturgicbases:crystal_lamp_air"}}: true while that block, item
     * or entity is registered. tools/gate_data.py puts it on every data file that names an entry of a switchable group.
     */
    public record ExistsCondition(net.minecraft.resources.ResourceLocation id) implements ICondition {
        public static final MapCodec<ExistsCondition> CODEC = net.minecraft.resources.ResourceLocation.CODEC.fieldOf("id")
                .xmap(ExistsCondition::new, ExistsCondition::id);

        @Override
        public boolean test(IContext context) {
            return net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id)
                    || net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id)
                    || net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(id);
        }

        @Override
        public MapCodec<? extends ICondition> codec() {
            return CODEC;
        }
    }

    static {
        CONDITIONS.register("feature", () -> FeatureCondition.CODEC);
        CONDITIONS.register("exists", () -> ExistsCondition.CODEC);
    }

    private TBConfig() {
    }

    /** A group's switch; on until the startup file has loaded (it loads in {@link #register}, before any registration). */
    public static boolean enabled(Feature feature) {
        return !SPEC.isLoaded() || ENABLED.get(feature).getAsBoolean();
    }

    /** A compat module's switch (the mod itself may still be absent). */
    public static boolean compat(Compat compat) {
        return !SPEC.isLoaded() || COMPAT.get(compat).getAsBoolean();
    }

    /** The {@code [compat] irons_artifice} switch. */
    public static boolean compatIronsArtifice() {
        return compat(Compat.IRONS_ARTIFICE);
    }

    // The group whose entries a registering class is adding: each class pushes its group when it starts loading and
    // pops it when done, so a class loaded from inside another one keeps its own group. Null is the always-on core.
    private static final java.util.ArrayDeque<java.util.Optional<Feature>> SCOPE = new java.util.ArrayDeque<>();

    public static void enter(Feature feature) {
        SCOPE.push(java.util.Optional.ofNullable(feature));
    }

    /** Changes the group of the class being loaded, for classes that hold several groups. */
    public static void scope(Feature feature) {
        SCOPE.pop();
        SCOPE.push(java.util.Optional.ofNullable(feature));
    }

    public static void leave() {
        SCOPE.pop();
    }

    /** Whether entries added now belong to a switched-on group. */
    static boolean scopeOpen() {
        java.util.Optional<Feature> f = SCOPE.peek();
        return f == null || f.isEmpty() || enabled(f.get());
    }

    static void register(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.STARTUP, SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
        CONDITIONS.register(bus);
    }
}
