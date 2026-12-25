package com.thaumaturgicbases.compat.primalartifice;

import com.thaumaturgicbases.TBRegistry;
import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.revolver.RevolverFrameItem;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Revolver frames made from Primal Artifice metals: Alchemium (reloads from any essentia, broken down into primals),
 * Bismuth (cracks armour) and Mirror (bounces). Nothing here is registered unless Primal Artifice is loaded; the frames'
 * numbers, recipes, research, models, textures and names live in the built-in pack {@code resourcepacks/primalartifice_compat}.
 */
public final class PrimalFrames {
    public static final String PA = "primalartifice";
    private static final String PACK = "resourcepacks/primalartifice_compat";

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThaumaturgicBases.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ThaumaturgicBases.MODID);

    /** Bismuth frame hits: a fifth less armour a level, the levels stacking up to the frame's most. */
    public static final DeferredHolder<MobEffect, MobEffect> CRACKED_ARMOR = EFFECTS.register("cracked_armor",
            () -> new CrackedArmor().addAttributeModifier(Attributes.ARMOR, ThaumaturgicBases.id("effect.cracked_armor"), -0.2,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    private PrimalFrames() {}

    public static void init(IEventBus modBus) {
        if (!ModList.get().isLoaded(PA) || !com.thaumaturgicbases.TBConfig.compat(com.thaumaturgicbases.TBConfig.Compat.PRIMAL_ARTIFICE) || !com.thaumaturgicbases.TBConfig.enabled(com.thaumaturgicbases.TBConfig.Feature.REVOLVER)) return;
        List<DeferredItem<RevolverFrameItem>> frames = Stream.of("alchemium", "bismuth", "mirror")
                .map(n -> ITEMS.registerItem("revolver_frame_" + n, RevolverFrameItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON))).toList();
        TBRegistry.TAB_STACKS.add(r -> frames.stream().map(f -> new ItemStack(f.get())).toList());
        ITEMS.register(modBus);
        EFFECTS.register(modBus);
        modBus.addListener(PrimalFrames::addPacks);
    }

    private static void addPacks(AddPackFindersEvent event) {
        event.addPackFinders(ThaumaturgicBases.id(PACK), event.getPackType(), Component.literal("Thaumaturgic Bases: Primal Artifice"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    private static final class CrackedArmor extends MobEffect {
        CrackedArmor() {
            super(MobEffectCategory.HARMFUL, 0x9C7BA8);
        }
    }
}
