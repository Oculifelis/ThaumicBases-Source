package com.thaumaturgicbases.client;

import com.thaumaturgicbases.client.ukulele.UkuleleClient;
import com.thaumaturgicbases.revolver.TBRevolver;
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
            e.registerEntityRenderer(TBRevolver.BULLET.get(), NoopRenderer::new);
        });
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(TBRevolver.AMMO_JAR_MENU.get(), AmmoJarScreen::new));
        modBus.addListener(RegisterParticleProvidersEvent.class, BloodParticle::providers);
        modBus.addListener(RevolverHold::extensions);
        NeoForge.EVENT_BUS.addListener(RevolverHold::tick);
        NeoForge.EVENT_BUS.addListener(RevolverHold::render);
        NeoForge.EVENT_BUS.addListener(LancetBlood::tick);
        UkuleleClient.init(modBus);
    }
}
