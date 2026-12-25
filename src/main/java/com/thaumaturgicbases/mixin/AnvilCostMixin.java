package com.thaumaturgicbases.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.thaumaturgicbases.menu.TBAnvilMenu;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Raises the anvil limit for TB's own anvils. A higher limit from another mod is kept. */
@Mixin(AnvilMenu.class)
abstract class AnvilCostMixin {
    @ModifyExpressionValue(method = "createResultInternal", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(JJJ)J"), require = 0)
    private long thaumaturgicbases$operationCost(long cost) {
        return (Object) this instanceof TBAnvilMenu menu ? menu.operationCost(cost) : cost;
    }

    @ModifyExpressionValue(method = "createResultInternal", at = @At(value = "CONSTANT", args = "intValue=40"), require = 0)
    private int thaumaturgicbases$levelLimit(int limit) {
        return (Object) this instanceof TBAnvilMenu menu ? Math.max(limit, menu.levelLimit()) : limit;
    }

    @ModifyExpressionValue(method = "createResultInternal", at = @At(value = "CONSTANT", args = "intValue=39"), require = 0)
    private int thaumaturgicbases$renameLimit(int limit) {
        return (Object) this instanceof TBAnvilMenu menu ? Math.max(limit, menu.levelLimit() - 1) : limit;
    }
}
