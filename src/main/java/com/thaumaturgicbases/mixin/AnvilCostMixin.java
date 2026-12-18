package com.thaumaturgicbases.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thaumaturgicbases.menu.TBAnvilMenu;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(AnvilMenu.class)
abstract class AnvilCostMixin {
    @ModifyExpressionValue(method = "createResultInternal", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(JJJ)J"))
    private long thaumaturgicbases$operationCost(long cost) {
        return (Object) this instanceof TBAnvilMenu menu ? menu.operationCost(cost) : cost;
    }

    @ModifyConstant(method = "createResultInternal", constant = @Constant(intValue = 40))
    private int thaumaturgicbases$levelLimit(int limit) {
        return (Object) this instanceof TBAnvilMenu menu ? menu.levelLimit() : limit;
    }

    @ModifyConstant(method = "createResultInternal", constant = @Constant(intValue = 39))
    private int thaumaturgicbases$renameLimit(int limit) {
        return (Object) this instanceof TBAnvilMenu menu ? menu.levelLimit() - 1 : limit;
    }
}
