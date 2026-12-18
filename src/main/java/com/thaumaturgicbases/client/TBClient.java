package com.thaumaturgicbases.client;

import com.thaumaturgicbases.TBComponents;
import com.thaumaturgicbases.TBExtras;
import com.thaumaturgicbases.TBParticles;
import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.client.ukulele.UkuleleClient;
import com.thaumaturgicbases.node.TBNodes;
import com.thaumaturgicbases.revolver.TBRevolver;
import com.thaumaturgicbases.TBDevices;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import java.util.List;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.LodestoneTracker;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client registrations: the ammo jar screen, how the revolver is held, the ukuleles, and the revolver bullet, which draws nothing itself (its trail is server-sent particles, as TB's sparkle). */
public final class TBClient {
    /**
     * Node focus models, in the order of the overrides tools/tbgen/to_1211.py writes into models/item/node_focus.json
     * (the cases of the 26.1.2 items/node_focus.json select). Property value = index + 1; 0 keeps the base model.
     */
    static final List<String> NODE_FOCUS_MODELS = List.of("brightness", "destruction", "efficiency", "hunger", "instability",
            "purity", "sinister", "speed", "stability", "taint");

    /** The frames, in the order of the overrides to_1211.py writes into models/item/revolver.json and musket.json, as above. */
    private static final List<String> FRAME_MODELS = List.of("flintlock", "blunderbuss", "vis", "executioner", "watcher", "bloodletter",
            "alchemium", "bismuth", "mirror", "ichorium");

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
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(TBClient::itemProperties));
        modBus.addListener(RegisterParticleProvidersEvent.class,
                e -> e.registerSpriteSet(TBParticles.FALLING_LEAF.get(), FallingLeafParticle.Provider::new));
    }

    private static void itemProperties() {
        // 26.1.2 range_dispatch on minecraft:compass: the lodestone target when tracked, else none (spins either way without a target).
        ItemProperties.register(TBExtras.THAUMINITE_COMPASS.get(), ResourceLocation.withDefaultNamespace("angle"),
                new CompassItemPropertyFunction((level, stack, entity) -> {
                    LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
                    return tracker == null ? null : tracker.target().orElse(null);
                }));
        // 26.1.2 select on the thaumaturgicbases:node_focus component.
        if (com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.NODE_TOOLS)) ItemProperties.register(TBNodes.NODE_FOCUS.get(), ThaumaturgicBases.id("node_focus"), (stack, level, entity, seed) -> {
            ResourceLocation id = stack.get(TBComponents.NODE_FOCUS.get());
            if (id == null || !id.getNamespace().equals(ThaumaturgicBases.MODID)) return 0.0F;
            return NODE_FOCUS_MODELS.indexOf(id.getPath()) + 1;
        });
        // 26.1.2 select on the frame's component.
        if (!com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.REVOLVER)) return;
        for (Item gun : List.of(TBRevolver.REVOLVER.get(), TBRevolver.MUSKET.get())) {
            ItemProperties.register(gun, ThaumaturgicBases.id("frame"), (stack, level, entity, seed) -> {
                TBRevolver.Level frame = stack.get(TBRevolver.SLOT_COMPONENTS.get(TBRevolver.FRAME_SLOT).get());
                if (frame == null) return 0.0F;
                ResourceLocation id = frame.upgrade();
                if (!id.getNamespace().equals(ThaumaturgicBases.MODID)) return 0.0F;
                return FRAME_MODELS.indexOf(id.getPath()) + 1;
            });
        }
        // 26.1.2 select on the awakened revolver's mode (only there with Thaumic Tinkerer). Property value = mode + 1.
        BuiltInRegistries.ITEM.getOptional(ThaumaturgicBases.id("awakened_ichorium_revolver")).ifPresent(gun ->
                ItemProperties.register(gun, ThaumaturgicBases.id("awakened_mode"),
                        (stack, level, entity, seed) -> stack.getOrDefault(TBRevolver.AWAKENED_MODE.get(), 0) + 1));
    }
}
