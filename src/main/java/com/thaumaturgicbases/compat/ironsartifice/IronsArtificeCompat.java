package com.thaumaturgicbases.compat.ironsartifice;

import com.thaumaturgicbases.TBConfig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

/**
 * Iron's Arms 'n' Artifice support. This class names no IAA type: with IAA absent or {@code [compat] irons_artifice}
 * off it returns at once, so nothing registers, no IAA class loads and the built-in pack stays out.
 */
public final class IronsArtificeCompat {
    public static final String IAA = "irons_artifice";

    private IronsArtificeCompat() {
    }

    public static boolean active() {
        return ModList.get().isLoaded(IAA) && TBConfig.compatIronsArtifice() && TBConfig.enabled(TBConfig.Feature.REVOLVER);
    }

    public static void init(IEventBus modBus) {
        if (!active()) return;
        IaaHooks.setup(modBus);
    }
}
