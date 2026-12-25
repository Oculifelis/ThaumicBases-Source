package com.thaumaturgicbases.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.thaumaturgicbases.spell.RemoteMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps a block screen opened by the Activation focus open past arm's length. Screens ask with 4 blocks to spare; clicks on blocks ask with less. */
@Mixin(Player.class)
abstract class PlayerReachMixin {
    @ModifyReturnValue(method = "isWithinBlockInteractionRange", at = @At("RETURN"), require = 0)
    private boolean thaumaturgicbases$remoteMenu(boolean within, BlockPos pos, double buffer) {
        return within || buffer >= 4.0 && RemoteMenu.reaches((Player) (Object) this, pos);
    }
}
