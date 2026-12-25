package com.thaumaturgicbases.compat.castersgauntlet;

import com.thaumaturgicbases.ThaumaturgicBases;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Optional Caster's Gauntlet support. Nothing here touches Caster's Gauntlet classes unless that mod is loaded.
 * Its parts, recipes, research, models, textures and names live in the built-in pack
 * {@code resourcepacks/casters_gauntlet_compat}, which is only added when Caster's Gauntlet is present.
 */
public final class GauntletCompat {
    public static final String CG = "casters_gauntlet";
    private static final String PACK = "resourcepacks/casters_gauntlet_compat";

    private GauntletCompat() {}

    public static void init(IEventBus modBus) {
        if (!ModList.get().isLoaded(CG) || !com.thaumaturgicbases.TBConfig.compat(com.thaumaturgicbases.TBConfig.Compat.CASTERS_GAUNTLET)) {
            return;
        }
        TBGauntletParts.register(modBus);
        modBus.addListener(GauntletCompat::addPacks);
    }

    private static void addPacks(AddPackFindersEvent event) {
        event.addPackFinders(ThaumaturgicBases.id(PACK), event.getPackType(), Component.literal("Thaumaturgic Bases: Caster's Gauntlet"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
        if (event.getPackType() == PackType.SERVER_DATA) {
            GauntletAssemblyPack.addPackFinder(event, ThaumaturgicBases.MODID);
        }
    }
}
