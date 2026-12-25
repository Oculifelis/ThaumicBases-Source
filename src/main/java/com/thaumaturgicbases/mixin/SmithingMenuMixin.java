package com.thaumaturgicbases.mixin;

import com.thaumaturgicbases.revolver.RevolverFrameItem;
import com.thaumaturgicbases.revolver.RevolverItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fitting a frame at a smithing table hands back the frame it replaces, on a shift-click too. */
@Mixin(SmithingMenu.class)
abstract class SmithingMenuMixin extends ItemCombinerMenu {
    private SmithingMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    }

    @Inject(method = "onTake", at = @At("HEAD"), require = 0)
    private void thaumaturgicbases$returnFrame(Player player, ItemStack taken, CallbackInfo ci) {
        ItemStack gun = getSlot(SmithingMenu.BASE_SLOT).getItem();
        if (player.level().isClientSide() || !(gun.getItem() instanceof RevolverItem)
                || !(getSlot(SmithingMenu.TEMPLATE_SLOT).getItem().getItem() instanceof RevolverFrameItem)) return;
        ItemStack old = RevolverItem.frameItem(gun, player.registryAccess());
        if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
    }
}
