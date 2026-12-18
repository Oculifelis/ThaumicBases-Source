package com.thaumaturgicbases.client;

import com.thaumaturgicbases.client.ukulele.UkuleleClient;
import com.thaumaturgicbases.revolver.TBRevolver;
import com.thaumaturgicbases.TBDevices;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client registrations: the ammo jar screen, how the revolver is held, the ukuleles, and the revolver bullet, which draws nothing itself (its trail is server-sent particles, as TB's sparkle). */
public final class TBClient {
    private TBClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.REVOLVER)) e.registerEntityRenderer(TBRevolver.BULLET.get(), NoopRenderer::new);
        });
        modBus.addListener(RegisterMenuScreensEvent.class, e -> {
            if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.REVOLVER)) e.register(TBRevolver.AMMO_JAR_MENU.get(), AmmoJarScreen::new);
            if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.ANVILS)) {
                e.register(TBDevices.THAUMIC_ANVIL_MENU.get(), AnvilScreen::new);
                e.register(TBDevices.VOID_ANVIL_MENU.get(), AnvilScreen::new);
            }
        });
        modBus.addListener(RegisterParticleProvidersEvent.class, BloodParticle::providers);
        modBus.addListener(ConnectedLampModel::register);
        modBus.addListener(MachineRenderers::renderers);
        modBus.addListener(MachineRenderers::tints);
        if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.REVOLVER)) {
            modBus.addListener(RevolverHold::extensions);
            modBus.addListener(GunCooldownOverlay::register);
            GunButtonsClient.init(modBus);
            NeoForge.EVENT_BUS.addListener(RevolverHold::tick);
            NeoForge.EVENT_BUS.addListener(RevolverHold::render);
        }
        modBus.addListener(GeoArmor::extensions);
        if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.TOOLS)) NeoForge.EVENT_BUS.addListener(LancetBlood::tick);
        UkuleleClient.init(modBus);
    }
}
