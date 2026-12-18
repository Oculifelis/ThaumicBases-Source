package com.thaumaturgicbases.block;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.leclowndu93150.thaumaturge.content.essentia.smeltery.BlockEntitySmelter;
import com.thaumaturgicbases.TBDataMaps;
import com.thaumaturgicbases.TBDevices;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

/** Remembers the boost of the fuel item it last lit (TB's isFuelAlumentum) and divides the smelt interval by it. */
public class AdvancedFurnaceBlockEntity extends BlockEntitySmelter {
    private static final int FUEL_SLOT = 1;
    private int boost = 1;

    public AdvancedFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(TBDevices.ADVANCED_FURNACE_BE.get(), pos, state);
    }

    /** The parent decrements the remaining burn time before checking whether to ignite the next fuel. */
    void checkFuel() {
        if (fuelRemaining <= 1) {
            var fuel = itemSlots().getStackInSlot(FUEL_SLOT);
            Integer value = fuel.isEmpty() ? null : fuel.getItemHolder().getData(TBDataMaps.FURNACE_FUEL_BOOST);
            boost = value == null ? 1 : Math.max(1, value);
        }
    }

    @Override
    public int ventInterval() {
        return Math.max(1, super.ventInterval() / (fuelRemaining > 0 ? boost : 1));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.thaumaturgicbases.advanced_alchemical_furnace");
    }

    @Override
    protected void saveAdditional(CompoundTag out, HolderLookup.Provider registries) {
        super.saveAdditional(out, registries);
        out.putInt("FuelBoost", boost);
    }

    @Override
    protected void loadAdditional(CompoundTag in, HolderLookup.Provider registries) {
        super.loadAdditional(in, registries);
        boost = Math.max(1, in.contains("FuelBoost") ? in.getInt("FuelBoost") : 1);
    }
}
