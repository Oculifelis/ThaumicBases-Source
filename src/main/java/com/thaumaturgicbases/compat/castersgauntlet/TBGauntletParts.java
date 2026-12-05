package com.thaumaturgicbases.compat.castersgauntlet;

import com.bocha.castersgauntlet.init.CastersGauntletModCreativeTabs;
import com.bocha.castersgauntlet.item.GauntletCapItem;
import com.leclowndu93150.thaumaturge.api.wands.WandCap;
import com.thaumaturgicbases.ThaumaturgicBases;
import java.util.List;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Thauminite finger caps and focus setting for the Caster's Gauntlet. The gauntlet cap mirrors the Thauminite
 * wand cap (0.85 vis cost, craft cost 6), as Caster's Gauntlet mirrors the base wand caps.
 */
final class TBGauntletParts {
    static final DeferredRegister<WandCap> CAPS = DeferredRegister.create(WandCap.REGISTRY_KEY, ThaumaturgicBases.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThaumaturgicBases.MODID);

    static final DeferredHolder<WandCap, WandCap> CAP_THAUMINITE = CAPS.register("gauntlet_thauminite",
            () -> new WandCap(0.85F, List.of(), 0.0F, 6, ThaumaturgicBases.id("textures/models/wand_cap_thauminite.png")));

    static final DeferredItem<Item> FINGER_CAPS_THAUMINITE_INERT = ITEMS.registerSimpleItem("finger_caps_thauminite_inert");
    static final DeferredItem<GauntletCapItem> FINGER_CAPS_THAUMINITE = ITEMS.registerItem("finger_caps_thauminite",
            p -> new GauntletCapItem(p, CAP_THAUMINITE));
    static final DeferredItem<Item> FOCUS_SETTING_THAUMINITE_INERT = ITEMS.registerSimpleItem("focus_setting_thauminite_inert");
    static final DeferredItem<GauntletCapItem> FOCUS_SETTING_THAUMINITE = ITEMS.registerItem("focus_setting_thauminite",
            p -> new GauntletCapItem(p, CAP_THAUMINITE));

    private TBGauntletParts() {}

    static void register(IEventBus modBus) {
        CAPS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(TBGauntletParts::fillTab);
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CastersGauntletModCreativeTabs.CASTERS_GAUNTLET.getKey())) {
            event.accept(FINGER_CAPS_THAUMINITE_INERT);
            event.accept(FINGER_CAPS_THAUMINITE);
            event.accept(FOCUS_SETTING_THAUMINITE_INERT);
            event.accept(FOCUS_SETTING_THAUMINITE);
        }
    }
}
