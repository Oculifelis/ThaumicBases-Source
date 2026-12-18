package com.thaumaturgicbases.client;

import com.thaumaturgicbases.TBConfig;
import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.revolver.GunButtons;
import com.thaumaturgicbases.revolver.GunCooldown;
import com.thaumaturgicbases.revolver.RevolverItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The client half of {@link GunButtons}: with the fire button on left, the attack key fires the gun instead of swinging,
 * hitting or mining, and the server is told the pick on joining and when the config changes.
 */
public final class GunButtonsClient {
    private GunButtonsClient() {
    }

    public static void init(IEventBus modBus) {
        GunButtons.clientPick(TBConfig::leftFire);
        NeoForge.EVENT_BUS.addListener(GunButtonsClient::attack);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, e -> tellServer());
        modBus.addListener(ModConfigEvent.Reloading.class, e -> {
            if (e.getConfig().getModId().equals(ThaumaturgicBases.MODID)) tellServer();
        });
    }

    private static void tellServer() {
        if (Minecraft.getInstance().getConnection() != null) ClientPacketDistributor.sendToServer(new GunButtons.Button(TBConfig.leftFire()));
    }

    private static void attack(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack() || !TBConfig.leftFire()) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        // The awakened revolver has its own attack key handling, whichever button is picked.
        if (player.getMainHandItem().getItem() instanceof RevolverItem gun && gun.attackFiresAlways()) return;
        InteractionHand hand = GunButtons.attackHand(player);
        if (hand == null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!GunCooldown.cooling(player.getItemInHand(hand), player.level())) ClientPacketDistributor.sendToServer(new GunButtons.Fire(hand));
    }
}
