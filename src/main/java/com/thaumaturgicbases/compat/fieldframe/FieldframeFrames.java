package com.thaumaturgicbases.compat.fieldframe;

import com.thaumaturgicbases.TBRegistry;
import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.revolver.RevolverFrameItem;
import com.thaumaturgicbases.revolver.RevolverItem;
import com.thaumaturgicbases.revolver.RevolverUpgrade;
import com.thaumaturgicbases.revolver.TBRevolver;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;

/**
 * Revolver frames with an RF battery, for Fieldframe Arcana: Dynamo (RF pays part of each reload's Aversio), Capacitor
 * (hold fire to charge a harder shot from RF) and Arc (RF makes each hit arc on to a nearby enemy). Nothing here is
 * registered unless Fieldframe Arcana is loaded; the numbers, recipes, research, models, textures and names live in the
 * built-in pack {@code resourcepacks/fieldframe_compat}. A gun with one of these frames takes RF from any charger.
 */
public final class FieldframeFrames {
    public static final String FA = "fieldframe_arcana";
    private static final String PACK = "resourcepacks/fieldframe_compat";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThaumaturgicBases.MODID);

    private FieldframeFrames() {}

    public static void init(IEventBus modBus) {
        if (!ModList.get().isLoaded(FA) || !com.thaumaturgicbases.TBConfig.compat(com.thaumaturgicbases.TBConfig.Compat.FIELDFRAME_ARCANA) || !com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.REVOLVER)) return;
        List<DeferredItem<RevolverFrameItem>> frames = Stream.of("dynamo", "capacitor", "arc")
                .map(n -> ITEMS.registerItem("revolver_frame_" + n, RevolverFrameItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON))).toList();
        TBRegistry.TAB_STACKS.add(r -> frames.stream().map(f -> new ItemStack(f.get())).toList());
        ITEMS.register(modBus);
        modBus.addListener(FieldframeFrames::addPacks);
        modBus.addListener(FieldframeFrames::capabilities);
    }

    private static void addPacks(AddPackFindersEvent event) {
        event.addPackFinders(ThaumaturgicBases.id(PACK), event.getPackType(), Component.literal("Thaumaturgic Bases: Fieldframe Arcana"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    /** The battery, only on a gun whose frame has one: chargers put RF in, nothing takes it out but the gun. */
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, ctx) -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) return null;
            Optional<RevolverUpgrade.Rf> rf = RevolverItem.rf(stack, server.registryAccess());
            return rf.map(r -> new ComponentEnergyStorage(stack, TBRevolver.ENERGY.get(), r.capacity(), r.maxInput(), 0)).orElse(null);
        }, TBRevolver.REVOLVER.get(), TBRevolver.MUSKET.get());
    }
}
