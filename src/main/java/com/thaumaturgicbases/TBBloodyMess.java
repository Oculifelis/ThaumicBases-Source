package com.thaumaturgicbases;

import net.minecraft.world.item.ArmorItem;
import com.thaumaturgicbases.block.SpikeBlock;
import com.thaumaturgicbases.item.VisGearArmorItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** TB.BloodyMess: spikes, bloody cloth and the bloody robes. */
public final class TBBloodyMess {
    static {
        TBConfig.enter(TBConfig.Feature.BLOODY_MESS);
    }

    /** Wiping a bloody spike with one of these gives bloody cloth (TB: Thaumcraft enchanted fabric). */
    public static final TagKey<Item> CLEANS_SPIKES = TagKey.create(Registries.ITEM, ThaumaturgicBases.id("cleans_spikes"));
    public static final TagKey<Item> REPAIRS_BLOODY_ROBES = TBMaterials.REPAIRS_BLOODY_ROBES;

    public static final DeferredBlock<SpikeBlock> IRON_SPIKE = TBRegistry.block("iron_spike", SpikeBlock::new, TBBloodyMess::spike);
    public static final DeferredBlock<SpikeBlock> THAUMIC_SPIKE = TBRegistry.block("thaumic_spike", SpikeBlock::new, TBBloodyMess::spike);
    public static final DeferredBlock<SpikeBlock> VOID_SPIKE = TBRegistry.block("void_spike", SpikeBlock::new, TBBloodyMess::spike);

    public static final DeferredItem<Item> BLOODY_CLOTH = TBRegistry.item("bloody_cloth", Item::new);

    public static final DeferredItem<VisGearArmorItem> BLOODY_CHEST = TBRegistry.item("bloody_chestplate",
            p -> robe(p, ArmorItem.Type.CHESTPLATE, "bloody_chestplate_health", Attributes.MAX_HEALTH, 0.2,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, EquipmentSlotGroup.CHEST));
    public static final DeferredItem<VisGearArmorItem> BLOODY_LEGS = TBRegistry.item("bloody_leggings",
            p -> robe(p, ArmorItem.Type.LEGGINGS, "bloody_leggings_knockback", Attributes.KNOCKBACK_RESISTANCE, 0.5,
                    AttributeModifier.Operation.ADD_VALUE, EquipmentSlotGroup.LEGS));
    public static final DeferredItem<VisGearArmorItem> BLOODY_BOOTS = TBRegistry.item("bloody_boots",
            p -> robe(p, ArmorItem.Type.BOOTS, "bloody_boots_speed", Attributes.MOVEMENT_SPEED, 0.1,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, EquipmentSlotGroup.FEET));

    private TBBloodyMess() {
    }

    private static BlockBehaviour.Properties spike(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion();
    }

    /** TB ItemBloodyArmor: each piece multiplies one attribute (operation 2 there, ADD_MULTIPLIED_TOTAL here). */
    private static VisGearArmorItem robe(Item.Properties p, ArmorItem.Type type, String id,
                                         net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
                                         double amount, AttributeModifier.Operation operation, EquipmentSlotGroup slot) {
        return new VisGearArmorItem(TBMaterials.ARMOR_BLOODY, TBMaterials.BLOODY_DURABILITY, type, p.rarity(Rarity.UNCOMMON),
                new VisGearArmorItem.Extra(attribute,
                        new AttributeModifier(ThaumaturgicBases.id(id), amount, operation), slot));
    }

    static void init() {
    }
    static {
        TBConfig.leave();
    }
}
