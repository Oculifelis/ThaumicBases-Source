package com.thaumaturgicbases.menu;

import com.thaumaturgicbases.TBDevices;
import com.thaumaturgicbases.block.TBAnvilBlock;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The vanilla anvil with TB's rules (ContainerThaumicAnvil / ContainerVoidAnvil). Thaumic: "too expensive" only from
 * 60 levels instead of 40, and a third of the wear chance. Void: every operation costs 3 levels and never wears it.
 */
public class TBAnvilMenu extends AnvilMenu {
    private static final int THAUMIC_CAP = 60;
    private static final int VOID_COST = 3;
    private static final float WEAR_CHANCE = 0.12F / 3;
    private final TBAnvilBlock anvil;

    public TBAnvilMenu(int id, Inventory inv, ContainerLevelAccess access, TBAnvilBlock anvil) {
        super(id, inv, access);
        this.anvil = anvil;
    }

    @Override
    protected boolean isValidBlock(BlockState state) {
        return state.is(anvil);
    }

    @Override
    public MenuType<?> getType() {
        return (anvil.isVoid ? TBDevices.VOID_ANVIL_MENU : TBDevices.THAUMIC_ANVIL_MENU).get();
    }

    public int levelLimit() {
        return THAUMIC_CAP;
    }

    public long operationCost(long vanilla) {
        return anvil.isVoid && vanilla > 0 ? VOID_COST : vanilla;
    }

    @Override
    protected void onTake(Player player, ItemStack carried) {
        super.onTake(player, carried);
        if (anvil.isVoid || player.hasInfiniteMaterials()) return;
        access.execute((level, pos) -> {
            BlockState state = level.getBlockState(pos);
            if (!state.is(anvil) || player.getRandom().nextFloat() >= WEAR_CHANCE) return;
            int damage = state.getValue(TBAnvilBlock.DAMAGE) + 1;
            if (damage > 2) {
                level.removeBlock(pos, false);
                level.levelEvent(1029, pos, 0);
            } else {
                level.setBlock(pos, state.setValue(TBAnvilBlock.DAMAGE, damage), 2);
            }
        });
    }
}
