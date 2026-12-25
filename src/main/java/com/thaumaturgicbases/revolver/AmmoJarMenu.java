package com.thaumaturgicbases.revolver;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * The revolver's ammo jars (TB ContainerRevolver, one jar there and three here): one jar of Aversio a slot, written
 * back to the revolver on every change. The revolver itself cannot be moved while the screen is open.
 */
public class AmmoJarMenu extends AbstractContainerMenu {
    private static final int FIRST_X = 88;
    private static final int SPACING = 18;
    private static final int JAR_Y = 22;

    private final Inventory inventory;
    private final int revolverSlot;
    private final ItemStack openedStack;
    private final SimpleContainer jars = new SimpleContainer(TBRevolver.JAR_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            save();
        }
    };
    /** Set once the jars are read in, and only on the server: from then on every change is written to the revolver. */
    private boolean saving;
    /** The gun's jars as this screen last read or wrote them. */
    private ItemContainerContents seen = ItemContainerContents.EMPTY;

    public AmmoJarMenu(int id, Inventory inventory, int revolverSlot) {
        super(TBRevolver.AMMO_JAR_MENU.get(), id);
        this.inventory = inventory;
        this.revolverSlot = revolverSlot;
        this.openedStack = inventory.getItem(revolverSlot);
        Player player = inventory.player;
        HolderLookup.Provider registries = player.registryAccess();
        if (!player.level().isClientSide()) {
            load();
        }
        for (int i = 0; i < TBRevolver.JAR_SLOTS; i++) {
            addSlot(new Slot(jars, i, FIRST_X + i * SPACING, JAR_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.is(TBRevolver.JARS) && RevolverItem.usableJar(stack, RevolverItem.alchemy(revolver(), registries), registries);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, 9 + row * 9 + col, 8 + col * 18, 110 + row * 18));
        }
        for (int col = 0; col < 9; col++) {
            boolean locked = col == revolverSlot;
            addSlot(new Slot(inventory, col, 8 + col * 18, 168) {
                @Override
                public boolean mayPickup(Player p) {
                    return !locked;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !locked;
                }
            });
        }
    }

    /** The revolver this screen belongs to. */
    public ItemStack revolver() {
        return inventory.getItem(revolverSlot);
    }

    /** The jar the next reload draws from, or -1. */
    public int activeJar() {
        HolderLookup.Provider registries = inventory.player.registryAccess();
        return RevolverItem.activeJar(jars.getItems(), RevolverItem.reload(revolver(), registries).aversio(), registries,
                RevolverItem.alchemy(revolver(), registries));
    }

    public int shots() {
        return revolver().getOrDefault(TBRevolver.SHOTS.get(), 0);
    }

    public int capacity() {
        return RevolverItem.reload(revolver(), inventory.player.registryAccess()).shots();
    }

    private void save() {
        ItemStack revolver = revolver();
        if (saving && stillValid(inventory.player)) {
            seen = ItemContainerContents.fromItems(jars.getItems());
            revolver.set(TBRevolver.JAR_CONTENTS.get(), seen);
        }
    }

    private void load() {
        saving = false;
        NonNullList<ItemStack> held = RevolverItem.jars(revolver());
        for (int i = 0; i < held.size(); i++) jars.setItem(i, held.get(i));
        seen = contents();
        saving = true;
    }

    private ItemContainerContents contents() {
        return revolver().getOrDefault(TBRevolver.JAR_CONTENTS.get(), ItemContainerContents.EMPTY);
    }

    /** Reads the jars in again when the gun changed them itself: a reload or a kill refund while the screen is open. */
    private void refresh() {
        if (saving && stillValid(inventory.player) && !contents().equals(seen)) load();
    }

    @Override
    public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (input == ContainerInput.SWAP && button == revolverSlot) return;
        refresh();
        super.clicked(slot, button, input, player);
    }

    @Override
    public boolean stillValid(Player player) {
        return revolver().getItem() instanceof RevolverItem
                && (player.level().isClientSide() || revolver() == openedStack);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index < TBRevolver.JAR_SLOTS) {
            if (!moveItemStackTo(stack, TBRevolver.JAR_SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, TBRevolver.JAR_SLOTS, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }
}
