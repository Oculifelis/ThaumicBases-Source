package com.thaumaturgicbases.compat.thaumictinkerer;

import com.thaumaturgicbases.revolver.GunCooldown;
import com.thaumaturgicbases.revolver.RevolverItem;
import com.thaumaturgicbases.revolver.TBRevolver;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * The awakened ichorium revolver: an ichorium-framed revolver with three modes, Titan, Tunnel and Storm. The attack key
 * fires it (through {@link FireRevolverPayload}); a plain use changes the mode; a sneaking use opens the jars.
 */
public class AwakenedRevolverItem extends RevolverItem {
    public static final int MODES = 3;

    public AwakenedRevolverItem(Properties properties) {
        super(properties);
    }

    public static int mode(ItemStack stack) {
        return stack.getOrDefault(TBRevolver.AWAKENED_MODE.get(), 0);
    }

    /** The mode's name, gray for the first and gold for the others. */
    public static Component modeName(int mode) {
        return Component.translatable("tooltip.thaumaturgicbases.awakened_mode." + mode)
                .withStyle(mode == 0 ? ChatFormatting.GRAY : ChatFormatting.GOLD);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(modeName(mode(stack)));
        super.appendHoverText(stack, ctx, display, out, flag);
        out.accept(Component.translatable("tooltip.thaumaturgicbases.awakened_controls").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean attackFiresAlways() {
        return true;
    }

    @Override
    protected boolean switchMode(Level level, Player player, ItemStack stack) {
        if (player.isShiftKeyDown()) return false;
        int next = (mode(stack) + 1) % MODES;
        stack.set(TBRevolver.AWAKENED_MODE.get(), next);
        if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(modeName(next));
        return true;
    }

    /**
     * The server side of the attack key: fires the awakened revolver in the main hand, unless the hand holds something
     * else or the gun is still cooling down. The same path as a plain revolver's use, so delay, ammo and recoil match.
     */
    public static InteractionResult attackFire(Player player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof AwakenedRevolverItem)) return InteractionResult.PASS;
        if (GunCooldown.cooling(stack, player.level())) return InteractionResult.FAIL;
        return RevolverItem.fire(player.level(), player, InteractionHand.MAIN_HAND);
    }
}
