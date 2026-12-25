package com.thaumaturgicbases.compat.ironsartifice;

import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.revolver.GunHooks;
import com.thaumaturgicbases.revolver.RevolverItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Everything IAA support adds, set up only through {@link IronsArtificeCompat#init}. */
final class IaaHooks implements GunHooks.Hooks {
    private static final String PACK = "resourcepacks/irons_artifice_compat";
    /** Rounds an empty revolver or musket reloads from; filled by the built-in pack from {@code #irons_artifice:ammo}. */
    static final TagKey<Item> BULLETS = TagKey.create(Registries.ITEM, ThaumaturgicBases.id("revolver_bullets"));

    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ThaumaturgicBases.MODID);
    static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<IaaModifierRecipe>> MODIFIER_RECIPE =
            SERIALIZERS.register("irons_artifice_modifier", () -> IaaModifierRecipe.SERIALIZER);

    private IaaHooks() {
    }

    static void setup(IEventBus modBus) {
        SERIALIZERS.register(modBus);
        modBus.addListener(IaaHooks::addPacks);
        NeoForge.EVENT_BUS.addListener(IaaHooks::tooltip);
        GunHooks.install(new IaaHooks());
        if (Boolean.getBoolean(ThaumaturgicBases.MODID + ".selftest")) NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> selfTest());
        ThaumaturgicBases.LOG.info("Iron's Arms 'n' Artifice support on");
    }

    /** Logs one {@code SELFTEST PASS} or {@code SELFTEST FAIL} line for the IAA mapping. */
    static void selfTest() {
        try {
            int[] n = {0};
            List<String> fails = IaaShotMapping.selfTest(n);
            if (fails.isEmpty()) ThaumaturgicBases.LOG.info("SELFTEST PASS irons_artifice mapping ({} modifiers)", n[0]);
            else fails.forEach(f -> ThaumaturgicBases.LOG.error("SELFTEST FAIL irons_artifice mapping: {}", f));
        } catch (Exception ex) {
            ThaumaturgicBases.LOG.error("SELFTEST FAIL irons_artifice mapping crashed", ex);
        }
    }

    private static void addPacks(AddPackFindersEvent event) {
        event.addPackFinders(ThaumaturgicBases.id(PACK), event.getPackType(), Component.literal("Thaumaturgic Bases: Iron's Arms 'n' Artifice"),
                PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    private static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof RevolverItem)) return;
        List<Item> fitted = IaaGunParts.fitted(stack);
        if (fitted.isEmpty()) return;
        event.getToolTip().add(Component.translatable("tooltip.thaumaturgicbases.irons_artifice_modifiers", fitted.size(), IaaGunParts.slots(stack))
                .withStyle(ChatFormatting.GRAY));
        for (Item item : fitted) event.getToolTip().add(Component.literal(" ").append(item.getName(new ItemStack(item))).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public GunHooks.ShotMods shotMods(ItemStack gun, Entity shooter) {
        return IaaShotMapping.map(gun, shooter);
    }

    @Override
    public int takeAmmo(Player player, ItemStack gun, int max) {
        if (player.hasInfiniteMaterials()) return hasAny(player.getInventory()) ? max : 0;
        Inventory inv = player.getInventory();
        int got = 0;
        for (int i = 0; i < inv.getContainerSize() && got < max; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(BULLETS)) continue;
            int n = Math.min(s.getCount(), max - got);
            s.shrink(n);
            got += n;
        }
        if (got > 0) inv.setChanged();
        return got;
    }

    private static boolean hasAny(Inventory inv) {
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(BULLETS)) return true;
        return false;
    }
}
