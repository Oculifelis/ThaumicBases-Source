package com.thaumaturgicbases.compat.thaumictinkerer;

import com.thaumaturgicbases.TBRegistry;
import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.revolver.RevolverFrameItem;
import com.thaumaturgicbases.revolver.TBRevolver;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import com.leclowndu93150.thaumaturge.api.infusion.InfusionCraftedEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The ichorium guns: the Ichorium Frame (the strongest plain frame; a kill refunds Aversio and each shot feeds on
 * temporary warp) and the Awakened Ichorium Revolver (three modes). Nothing here is registered unless Thaumic Tinkerer
 * is loaded; the numbers, recipes, research, models, textures and names live in the built-in pack
 * {@code resourcepacks/thaumictinkerer_compat}.
 */
public final class TinkererGuns {
    public static final String TK = "thaumaturgictinkerer";
    private static final String PACK = "resourcepacks/thaumictinkerer_compat";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThaumaturgicBases.MODID);

    private static DeferredItem<AwakenedRevolverItem> awakened;

    private TinkererGuns() {}

    /** Thaumic Tinkerer is loaded, its switch is on and the revolver is on. */
    public static boolean active() {
        return ModList.get().isLoaded(TK) && com.thaumaturgicbases.TBConfig.compat(com.thaumaturgicbases.TBConfig.Compat.THAUMIC_TINKERER) && com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.REVOLVER);
    }

    public static void init(IEventBus modBus) {
        if (!active()) return;
        DeferredItem<RevolverFrameItem> frame = ITEMS.registerItem("revolver_frame_ichorium", RevolverFrameItem::new,
                new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
        awakened = ITEMS.register("awakened_ichorium_revolver", id -> new AwakenedRevolverItem(
                TBRevolver.gun(new Item.Properties()).rarity(Rarity.EPIC).component(TBRevolver.AWAKENED_MODE.get(), 0)
                        .component(TBRevolver.SLOT_COMPONENTS.get(TBRevolver.FRAME_SLOT).get(),
                                new TBRevolver.Level(ThaumaturgicBases.id("ichorium"), 1))));
        TBRegistry.TAB_STACKS.add(r -> List.of(new ItemStack(frame.get()), new ItemStack(awakened.get())));
        ITEMS.register(modBus);
        modBus.addListener(TinkererGuns::addPacks);
        NeoForge.EVENT_BUS.addListener(TinkererGuns::keepGunData);
        modBus.addListener(FireRevolverPayload::register);
    }

    private static void addPacks(AddPackFindersEvent event) {
        event.addPackFinders(ThaumaturgicBases.id(PACK), event.getPackType(), Component.literal("Thaumaturgic Bases: Thaumic Tinkerer"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    private static void keepGunData(InfusionCraftedEvent event) {
        event.setResult(awaken(event.getCatalyst(), event.getResult()));
    }

    /**
     * The awakened revolver keeps what the revolver it was infused from carried: its jars, loaded shots, upgrades, name
     * and wear. Any other result is given back as it is.
     */
    public static ItemStack awaken(ItemStack catalyst, ItemStack result) {
        if (awakened == null || !result.is(awakened.get()) || !catalyst.is(TBRevolver.REVOLVER.get())) return result;
        ItemStack out = result.copy();
        out.applyComponents(catalyst.getComponentsPatch());
        return out;
    }
}
