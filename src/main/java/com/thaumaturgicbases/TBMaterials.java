package com.thaumaturgicbases;

import java.util.EnumMap;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.armortrim.TrimMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Tool and armour materials. TC4 values: thauminite tools (3, 974, 7F, 2.8F, 15), armour (27, {3, 8, 6, 3}, 17). */
public final class TBMaterials {
    public static final TagKey<Item> INGOTS_THAUMINITE = TagKey.create(Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ingots/thauminite"));

    public static final Tier TOOL_THAUMINITE = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 974, 7.0F, 2.8F, 15,
            () -> Ingredient.of(INGOTS_THAUMINITE));

    /** Armour durability multiplier (TC4's 27). */
    public static final int ARMOR_DURABILITY = 27;

    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, ThaumaturgicBases.MODID);
    /** Layer textures: textures/models/armor/thauminite_layer_1.png and _layer_2.png. */
    public static final Holder<ArmorMaterial> ARMOR_THAUMINITE = ARMOR_MATERIALS.register("thauminite", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.BOOTS, 3);
                m.put(ArmorItem.Type.LEGGINGS, 6);
                m.put(ArmorItem.Type.CHESTPLATE, 8);
                m.put(ArmorItem.Type.HELMET, 3);
                m.put(ArmorItem.Type.BODY, 8);
            }),
            17, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(INGOTS_THAUMINITE),
            List.of(new ArmorMaterial.Layer(ThaumaturgicBases.id("thauminite"))), 1.0F, 0.0F));

    /** TB bloodyA: ("TBBLOODY", 21, {2, 6, 5, 2}, 21). Layer textures: textures/models/armor/bloody_layer_1.png and _layer_2.png. */
    public static final int BLOODY_DURABILITY = 21;
    public static final TagKey<Item> REPAIRS_BLOODY_ROBES = TagKey.create(Registries.ITEM, ThaumaturgicBases.id("repairs_bloody_robes"));
    public static final Holder<ArmorMaterial> ARMOR_BLOODY = ARMOR_MATERIALS.register("bloody", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                m.put(ArmorItem.Type.BOOTS, 2);
                m.put(ArmorItem.Type.LEGGINGS, 5);
                m.put(ArmorItem.Type.CHESTPLATE, 6);
                m.put(ArmorItem.Type.HELMET, 2);
                m.put(ArmorItem.Type.BODY, 6);
            }),
            21, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(REPAIRS_BLOODY_ROBES),
            List.of(new ArmorMaterial.Layer(ThaumaturgicBases.id("bloody"))), 0.0F, 0.0F));

    public static final ResourceKey<TrimMaterial> TRIM_THAUMINITE = ResourceKey.create(Registries.TRIM_MATERIAL, ThaumaturgicBases.id("thauminite"));

    private TBMaterials() {
    }

    private static final class Util {
        static <T> T make(T t, java.util.function.Consumer<T> f) {
            f.accept(t);
            return t;
        }
    }

    static void register(IEventBus bus) {
        ARMOR_MATERIALS.register(bus);
    }
}
