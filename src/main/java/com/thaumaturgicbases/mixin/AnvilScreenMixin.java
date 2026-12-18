package com.thaumaturgicbases.mixin;

import com.thaumaturgicbases.menu.TBAnvilMenu;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin {
    @ModifyConstant(method = "extractLabels", constant = @Constant(intValue = 40))
    private int thaumaturgicbases$displayLimit(int limit) {
        return ((AnvilScreen) (Object) this).getMenu() instanceof TBAnvilMenu menu ? menu.levelLimit() : limit;
    }
}
