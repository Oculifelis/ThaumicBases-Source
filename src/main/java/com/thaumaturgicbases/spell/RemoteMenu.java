package com.thaumaturgicbases.spell;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.phys.Vec3;

/**
 * The block screens opened from afar by the Activation focus. Such a screen counts as within reach for as long as it is the
 * one open and the player stays within the spell's range; every other check a screen makes on its block still holds.
 */
public final class RemoteMenu {
    private record Open(WeakReference<AbstractContainerMenu> menu, BlockPos pos, double range) {
    }

    /** Server thread only. */
    private static final Map<Player, Open> OPEN = new WeakHashMap<>();

    private RemoteMenu() {
    }

    static void opened(Player player, BlockPos pos, double range) {
        OPEN.put(player, new Open(new WeakReference<>(player.containerMenu), pos.immutable(), range));
    }

    /** Whether {@code pos} (or the other half of a double chest beside it) is the block of the player's remote screen. */
    public static boolean reaches(Player player, BlockPos pos) {
        if (player.level().isClientSide() || OPEN.isEmpty()) return false;
        Open open = OPEN.get(player);
        if (open == null) return false;
        if (open.menu.get() != player.containerMenu) {
            OPEN.remove(player);
            return false;
        }
        return open.pos.distManhattan(pos) <= 1 && player.distanceToSqr(Vec3.atCenterOf(open.pos)) <= open.range * open.range;
    }
}
