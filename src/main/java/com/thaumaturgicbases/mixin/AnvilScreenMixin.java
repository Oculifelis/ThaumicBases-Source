package com.thaumaturgicbases.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thaumaturgicbases.menu.TBAnvilMenu;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin {
    @ModifyExpressionValue(method = "extractLabels", at = @At(value = "CONSTANT", args = "intValue=40"), require = 0)
    private int thaumaturgicbases$displayLimit(int limit) {
        return ((AnvilScreen) (Object) this).getMenu() instanceof TBAnvilMenu menu ? Math.max(limit, menu.levelLimit()) : limit;
    }
}
