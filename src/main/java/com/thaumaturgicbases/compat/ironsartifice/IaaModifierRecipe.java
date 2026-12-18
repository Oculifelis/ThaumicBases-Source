package com.thaumaturgicbases.compat.ironsartifice;

import com.mojang.serialization.MapCodec;
import com.thaumaturgicbases.revolver.RevolverItem;
import io.redspace.irons_artifice.modifier.ModifierItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Fits IAA modifiers to the revolver and musket at a crafting table. The gun and one modifier give the gun with that
 * modifier added, up to as many as the matching IAA gun takes. The gun alone gives the gun back without its last modifier,
 * and that modifier stays in the grid. Only modifiers in {@code #thaumaturgicbases:gun_modifiers} whose every effect our
 * guns carry can be fitted; any other modifier makes no recipe.
 */
public final class IaaModifierRecipe extends CustomRecipe {
    public static final IaaModifierRecipe INSTANCE = new IaaModifierRecipe();
    public static final RecipeSerializer<IaaModifierRecipe> SERIALIZER = new RecipeSerializer<>() {
        private final MapCodec<IaaModifierRecipe> codec = MapCodec.unit(INSTANCE);
        private final StreamCodec<RegistryFriendlyByteBuf, IaaModifierRecipe> stream = StreamCodec.unit(INSTANCE);

        @Override
        public MapCodec<IaaModifierRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, IaaModifierRecipe> streamCodec() {
            return stream;
        }
    };

    private IaaModifierRecipe() {
        super(CraftingBookCategory.EQUIPMENT);
    }

    /** The gun's slot and, when fitting, the modifier's slot (-1 when removing); null when the grid is neither. */
    private static int[] find(CraftingInput input) {
        int gun = -1;
        int mod = -1;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof RevolverItem && gun < 0) gun = i;
            else if (s.getItem() instanceof ModifierItem && mod < 0 && IaaShotMapping.fits(s.getItem())) mod = i;
            else return null;
        }
        if (gun < 0) return null;
        ItemStack g = input.getItem(gun);
        List<ResourceLocation> fitted = IaaGunParts.ids(g);
        if (mod < 0) return fitted.isEmpty() ? null : new int[]{gun, -1};
        return fitted.size() < IaaGunParts.slots(g) ? new int[]{gun, mod} : null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return find(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        int[] at = find(input);
        if (at == null) return ItemStack.EMPTY;
        ItemStack gun = input.getItem(at[0]).copyWithCount(1);
        List<ResourceLocation> fitted = new ArrayList<>(IaaGunParts.ids(gun));
        if (at[1] >= 0) fitted.add(BuiltInRegistries.ITEM.getKey(input.getItem(at[1]).getItem()));
        else fitted.remove(fitted.size() - 1);
        IaaGunParts.set(gun, fitted);
        return gun;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        int[] at = find(input);
        if (at != null && at[1] < 0) {
            List<ResourceLocation> fitted = IaaGunParts.ids(input.getItem(at[0]));
            BuiltInRegistries.ITEM.getOptional(fitted.get(fitted.size() - 1)).ifPresent(item -> left.set(at[0], new ItemStack(item)));
        }
        return left;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<IaaModifierRecipe> getSerializer() {
        return IaaHooks.MODIFIER_RECIPE.get();
    }
}
