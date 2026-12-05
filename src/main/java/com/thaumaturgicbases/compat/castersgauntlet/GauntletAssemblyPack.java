package com.thaumaturgicbases.compat.castersgauntlet;

import com.bocha.castersgauntlet.item.GauntletCapItem;
import com.bocha.castersgauntlet.item.GauntletRodItem;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.leclowndu93150.thaumaturge.api.wands.WandRod;
import com.leclowndu93150.thaumaturge.content.wands.WandEconomy;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Serves a Caster's Gauntlet recipe for every finger caps and circuit inlay pair that Caster's Gauntlet does not
 * ship itself, so parts added by any mod combine with every other mod's parts. The same class ships in several mods;
 * each one serves identical files under identical ids, so duplicates override each other harmlessly.
 * The pack sits at the bottom of the list, so a datapack can replace or remove any of these recipes.
 * Loaded only when Caster's Gauntlet is installed.
 */
public final class GauntletAssemblyPack implements PackResources {
    private static final String CG = "casters_gauntlet";
    private static final String FINGER_CAPS = "finger_caps_";
    private static final String FOCUS_SETTING = "focus_setting_";
    private static final String INLAY = "magic_circuit_inlay_";

    private final PackLocationInfo location;
    private @Nullable Map<ResourceLocation, byte[]> entries;

    private GauntletAssemblyPack(PackLocationInfo location) {
        this.location = location;
    }

    /** Adds the generated pack for this mod. Call from the mod bus only when Caster's Gauntlet is loaded. */
    public static void addPackFinder(AddPackFindersEvent event, String modid) {
        if (event.getPackType() != PackType.SERVER_DATA) {
            return;
        }
        event.addRepositorySource(consumer -> {
            PackLocationInfo info = new PackLocationInfo(modid + "_gauntlet_assembly", Component.literal("Gauntlet Assembly"), PackSource.BUILT_IN, Optional.empty());
            Pack.Metadata metadata = new Pack.Metadata(Component.literal("Caster's Gauntlet recipes for parts from other mods"), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of(), true);
            consumer.accept(new Pack(info, new Pack.ResourcesSupplier() {
                @Override
                public PackResources openPrimary(PackLocationInfo i) {
                    return new GauntletAssemblyPack(i);
                }

                @Override
                public PackResources openFull(PackLocationInfo i, Pack.Metadata m) {
                    return new GauntletAssemblyPack(i);
                }
            }, metadata, new PackSelectionConfig(true, Pack.Position.BOTTOM, false)));
        });
    }

    private synchronized Map<ResourceLocation, byte[]> entries() {
        if (entries == null) {
            entries = generate();
        }
        return entries;
    }

    private static Map<ResourceLocation, byte[]> generate() {
        Map<ResourceLocation, ResourceLocation> fingerCaps = new LinkedHashMap<>();
        Map<ResourceLocation, ResourceLocation> settings = new LinkedHashMap<>();
        Map<ResourceLocation, ResourceLocation> inlays = new LinkedHashMap<>();
        Registry<WandCap> caps = TTWandParts.CAPS.getRegistry().get();
        Registry<WandRod> rods = TTWandParts.RODS.getRegistry().get();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            String path = itemId.getPath();
            if (item instanceof GauntletCapItem capItem && !path.endsWith("_inert")) {
                WandCap cap = capItem.cap();
                ResourceLocation capId = cap == null ? null : caps.getKey(cap);
                if (capId == null) {
                    continue;
                }
                if (path.startsWith(FINGER_CAPS)) {
                    fingerCaps.putIfAbsent(capId, itemId);
                } else if (path.startsWith(FOCUS_SETTING)) {
                    settings.putIfAbsent(capId, itemId);
                }
            } else if (item instanceof GauntletRodItem rodItem && path.startsWith(INLAY)) {
                WandRod rod = rodItem.rod();
                ResourceLocation rodId = rod == null ? null : rods.getKey(rod);
                if (rodId != null) {
                    inlays.putIfAbsent(rodId, itemId);
                }
            }
        }
        Map<ResourceLocation, byte[]> out = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, ResourceLocation> capEntry : fingerCaps.entrySet()) {
            WandCap cap = caps.get(capEntry.getKey());
            for (Map.Entry<ResourceLocation, ResourceLocation> rodEntry : inlays.entrySet()) {
                if (capEntry.getKey().getNamespace().equals(CG) && rodEntry.getKey().getNamespace().equals(CG)) {
                    continue;
                }
                WandRod rod = rods.get(rodEntry.getKey());
                if (cap == null || rod == null) {
                    continue;
                }
                ResourceLocation capId = capEntry.getKey();
                ResourceLocation rodId = rodEntry.getKey();
                String name = capId.getNamespace() + "_" + capId.getPath() + "_" + rodId.getNamespace() + "_" + rodId.getPath();
                ResourceLocation file = ResourceLocation.fromNamespaceAndPath(CG, "recipe/gauntlet/compat/" + name + ".json");
                ResourceLocation setting = settings.get(capId);
                out.put(file, recipe(capId, rodId, capEntry.getValue(), setting, rodEntry.getValue(), gate(rodId, rod), WandEconomy.PRIMAL_COUNT * cap.craftCost() * rod.craftCost()));
            }
        }
        return out;
    }

    /** The research that unlocks a gauntlet with this inlay: the rod's own assembly research, else Caster's Gauntlet's inlay entry. */
    private static String gate(ResourceLocation rodId, WandRod rod) {
        if (rod.assemblyResearch() != null) {
            return rod.assemblyResearch().toString();
        }
        if (rodId.getNamespace().equals(CG)) {
            return rodId.getPath().equals("wood") ? CG + ":base_casters_gauntlet" : CG + ":inlay_" + rodId.getPath();
        }
        return rodId.getNamespace() + ":inlay_" + rodId.getPath();
    }

    private static byte[] recipe(ResourceLocation capId, ResourceLocation rodId, ResourceLocation fingerCaps, @Nullable ResourceLocation setting, ResourceLocation inlay, String gate, int vis) {
        JsonArray ingredients = new JsonArray();
        ingredients.add(setting != null ? item(setting.toString()) : tag(CG + ":focus_setting"));
        ingredients.add(item(fingerCaps.toString()));
        ingredients.add(item(inlay.toString()));
        ingredients.add(item("minecraft:leather"));
        JsonObject research = new JsonObject();
        research.addProperty("entry", gate);
        JsonObject parts = new JsonObject();
        parts.addProperty("cap", capId.toString());
        parts.addProperty("rod", rodId.toString());
        JsonObject components = new JsonObject();
        components.add("thaumaturge:wand_parts", parts);
        JsonObject result = new JsonObject();
        result.addProperty("id", CG + ":casters_gauntlet_basic");
        result.addProperty("count", 1);
        result.add("components", components);
        JsonObject json = new JsonObject();
        json.addProperty("type", "thaumaturge:arcane_workbench_shapeless");
        json.add("crystals", new JsonArray());
        json.add("ingredients", ingredients);
        json.add("research", research);
        json.add("result", result);
        json.addProperty("vis", vis);
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static JsonObject item(String id) {
        JsonObject o = new JsonObject();
        o.addProperty("item", id);
        return o;
    }

    private static JsonObject tag(String id) {
        JsonObject o = new JsonObject();
        o.addProperty("tag", id);
        return o;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... path) {
        return null;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        if (type != PackType.SERVER_DATA) {
            return null;
        }
        byte[] data = entries().get(id);
        return data == null ? null : () -> new ByteArrayInputStream(data);
    }

    @Override
    public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
        if (type != PackType.SERVER_DATA || !namespace.equals(CG)) {
            return;
        }
        for (Map.Entry<ResourceLocation, byte[]> entry : entries().entrySet()) {
            if (entry.getKey().getPath().startsWith(directory)) {
                byte[] data = entry.getValue();
                output.accept(entry.getKey(), () -> new ByteArrayInputStream(data));
            }
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.SERVER_DATA ? Set.of(CG) : Set.of();
    }

    @Override
    @Nullable
    public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) {
        return null;
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public void close() {}
}
