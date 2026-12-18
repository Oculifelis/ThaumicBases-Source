package com.thaumaturgicbases.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;

/** TB ItemMortarAndPestle: stays in the crafting grid one point more worn, until it breaks. */
public class MortarItem extends Item {
    public MortarItem(Properties props) {
        super(props);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        int damage = stack.getOrDefault(DataComponents.DAMAGE, 0) + 1;
        if (damage >= stack.getOrDefault(DataComponents.MAX_DAMAGE, 0)) return ItemStack.EMPTY;
        ItemStack out = stack.copyWithCount(1);
        out.set(DataComponents.DAMAGE, damage);
        return out;
    }
}
