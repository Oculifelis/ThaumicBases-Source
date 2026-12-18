package com.thaumaturgicbases.compat.ironsartifice;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The IAA modifiers fitted to a revolver or musket, kept as item ids in the gun's custom data. Plain custom data needs
 * nothing registered, so a gun keeps its other parts, and the world loads, after IAA or the switch is taken away.
 */
public final class IaaGunParts {
    static final String KEY = "irons_artifice_modifiers";

    private IaaGunParts() {
    }

    public static List<ResourceLocation> ids(ItemStack gun) {
        CustomData data = gun.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(KEY)) return List.of();
        ListTag list = data.copyTag().getList(KEY, Tag.TAG_STRING);
        List<ResourceLocation> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(list.getString(i));
            if (id != null) out.add(id);
        }
        return out;
    }

    /** The fitted modifier items that are still registered and still fit (see {@link IaaShotMapping#fits}). */
    static List<Item> fitted(ItemStack gun) {
        List<Item> out = new ArrayList<>();
        for (ResourceLocation id : ids(gun)) BuiltInRegistries.ITEM.getOptional(id).filter(IaaShotMapping::fits).ifPresent(out::add);
        return out;
    }

    /** How many modifiers the gun takes: as many as the IAA gun it stands for. */
    public static int slots(ItemStack gun) {
        return IaaShotMapping.reference(gun).modifierSlots();
    }

    public static void set(ItemStack gun, List<ResourceLocation> ids) {
        CustomData.update(DataComponents.CUSTOM_DATA, gun, tag -> write(tag, ids));
    }

    private static void write(CompoundTag tag, List<ResourceLocation> ids) {
        if (ids.isEmpty()) {
            tag.remove(KEY);
            return;
        }
        ListTag list = new ListTag();
        for (ResourceLocation id : ids) list.add(StringTag.valueOf(id.toString()));
        tag.put(KEY, list);
    }
}
