package com.thaumaturgicbases.revolver;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A revolver frame. A smithing table fits it onto a revolver; this only says how. */
public class RevolverFrameItem extends Item {
    public RevolverFrameItem(Item.Properties props) {
        super(props);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable("item.thaumaturgicbases.revolver_frame.fit").withStyle(ChatFormatting.GRAY));
    }
}
