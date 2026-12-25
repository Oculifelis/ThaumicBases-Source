package com.thaumaturgicbases.compat.taintedmagic;

import com.thaumaturgicbases.TBRegistry;
import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.revolver.RevolverFrameItem;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Revolver frames of Warpwood, shadow metal and taint crystal: Taint Crystal (a taint cloud on hit), Echo (a shadow
 * fires each shot again) and Hollow (shots pass through walls and split). Nothing here is registered unless Tainted
 * Magic is loaded; the frames' numbers, recipes, research, models, textures and names live in the built-in pack
 * {@code resourcepacks/taintedmagic_compat}.
 */
public final class TaintedFrames {
    public static final String TM = "taintedmagic";
    private static final String PACK = "resourcepacks/taintedmagic_compat";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThaumaturgicBases.MODID);

    private TaintedFrames() {}

    public static void init(IEventBus modBus) {
        if (!ModList.get().isLoaded(TM) || !com.thaumaturgicbases.TBConfig.compat(com.thaumaturgicbases.TBConfig.Compat.TAINTED_MAGIC) || !com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.REVOLVER)) return;
        List<DeferredItem<RevolverFrameItem>> frames = Stream.of("taint_crystal", "echo", "hollow")
                .map(n -> ITEMS.registerItem("revolver_frame_" + n, RevolverFrameItem::new, p -> p.stacksTo(16).rarity(Rarity.UNCOMMON))).toList();
        TBRegistry.TAB_STACKS.add(r -> frames.stream().map(f -> new ItemStack(f.get())).toList());
        ITEMS.register(modBus);
        modBus.addListener(TaintedFrames::addPacks);
    }

    private static void addPacks(AddPackFindersEvent event) {
        event.addPackFinders(ThaumaturgicBases.id(PACK), event.getPackType(), Component.literal("Thaumaturgic Bases: Tainted Magic"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}
