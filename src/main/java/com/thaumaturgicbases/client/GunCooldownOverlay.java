package com.thaumaturgicbases.client;

import com.thaumaturgicbases.revolver.GunCooldown;
import com.thaumaturgicbases.revolver.RevolverItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/** Shades a gun's slot while it waits out its delay, as vanilla shades an item on cooldown, but for that gun alone. */
public final class GunCooldownOverlay {
    private GunCooldownOverlay() {
    }

    private static final IItemDecorator SHADE = (g, font, stack, x, y) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        float left = GunCooldown.percent(stack, mc.level.getGameTime(), mc.getTimer().getGameTimeDeltaPartialTick(true));
        if (left > 0.0F) {
            int top = y + Mth.floor(16.0F * (1.0F - left));
            g.fill(RenderType.guiOverlay(), x, top, x + 16, top + Mth.ceil(16.0F * left), Integer.MAX_VALUE);
        }
        return false;
    };

    public static void register(RegisterItemDecorationsEvent event) {
        BuiltInRegistries.ITEM.stream().filter(i -> i instanceof RevolverItem).forEach(i -> event.register(i, SHADE));
    }
}
