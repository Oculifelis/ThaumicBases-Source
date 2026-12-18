package com.thaumaturgicbases.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.jspecify.annotations.Nullable;

/** TB ItemMortarAndPestle: stays in the crafting grid one point more worn, until it breaks. */
public class MortarItem extends Item {
    public MortarItem(Properties props) {
        super(props);
    }

    @Override
    public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance stack) {
        int damage = stack.getOrDefault(DataComponents.DAMAGE, 0) + 1;
        if (damage >= stack.getOrDefault(DataComponents.MAX_DAMAGE, 0)) return null;
        ItemStack result;
        if (stack instanceof ItemStack input) result = input.copyWithCount(1);
        else if (stack instanceof ItemStackTemplate template) result = template.withCount(1).create();
        else result = new ItemStack(this);
        result.set(DataComponents.DAMAGE, damage);
        return ItemStackTemplate.fromNonEmptyStack(result);
    }
}
