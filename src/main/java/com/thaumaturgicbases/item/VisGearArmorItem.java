package com.thaumaturgicbases.item;

import com.leclowndu93150.thaumaturge.api.items.IVisDiscountGear;
import com.thaumaturgicbases.TBDataMaps;
import com.thaumaturgicbases.TBMaterials;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import org.jetbrains.annotations.Nullable;

/** Armour piece whose vis discount comes from the thaumaturgicbases:vis_discount data map; Thaumaturge turns it into an attribute. */
public class VisGearArmorItem extends ArmorItem implements IVisDiscountGear {
    /** One extra attribute modifier on top of the material's armour values (the bloody robes). */
    public record Extra(Holder<Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
    }

    private final @Nullable Extra extra;
    private @Nullable ItemAttributeModifiers modifiers;

    public VisGearArmorItem(ArmorItem.Type type, Properties properties) {
        this(TBMaterials.ARMOR_THAUMINITE, TBMaterials.ARMOR_DURABILITY, type, properties, null);
    }

    public VisGearArmorItem(Holder<ArmorMaterial> material, int durability, ArmorItem.Type type, Properties properties, @Nullable Extra extra) {
        super(material, type, properties.durability(type.getDurability(durability)));
        this.extra = extra;
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers() {
        if (extra == null) return super.getDefaultAttributeModifiers();
        if (modifiers == null) {
            modifiers = super.getDefaultAttributeModifiers().withModifierAdded(extra.attribute(), extra.modifier(), extra.slot());
        }
        return modifiers;
    }

    @Override
    public int getVisDiscount(ItemStack stack) {
        return TBDataMaps.visDiscount(stack);
    }
}
