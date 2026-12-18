package com.thaumaturgicbases.compat.thaumictinkerer;

import com.thaumaturgicbases.revolver.GunCooldown;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The awakened revolver's attack key: a left click never swings, mines or hits with it. It asks the server to fire
 * instead, once per press and again while held, as fast as the gun's delay allows.
 */
public final class TinkererGunsClient {
    private TinkererGunsClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TinkererGunsClient::attack);
    }

    private static void attack(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(player.getMainHandItem().getItem() instanceof AwakenedRevolverItem)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!GunCooldown.cooling(player.getMainHandItem(), player.level())) ClientPacketDistributor.sendToServer(FireRevolverPayload.INSTANCE);
    }
}
