package com.thaumaturgicbases.client.ukulele;

import com.thaumaturgicbases.TBDataMaps;
import com.thaumaturgicbases.item.UkuleleItem;
import com.thaumaturgicbases.item.UkuleleSong;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** A player in the middle of a song. Each time someone starts playing, one of the holds is picked at random. */
public record UkulelePlaying(String name, UkulelePose pose) {
    private static final int DEFAULT_DELAY = 8;
    /** The hold picked and the latest tick of playing seen. */
    private static final Map<LivingEntity, int[]> HOLDS = new WeakHashMap<>();

    static String name(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().replace("ukulele_", "");
    }

    /** What {@code player} is seen playing in third person, or null. */
    public static UkulelePlaying of(AbstractClientPlayer player, float partialTick) {
        return of(player, false, partialTick, player.getSkin().model() == PlayerSkin.Model.SLIM);
    }

    /** What {@code user} is playing, or null. */
    public static UkulelePlaying of(LivingEntity user, boolean firstPerson, float partialTick, boolean slim) {
        ItemStack stack = user.getUseItem();
        if (!user.isUsingItem() || !(stack.getItem() instanceof UkuleleItem)) {
            HOLDS.remove(user);
            return null;
        }
        String name = name(stack);
        if (!UkuleleModel.exists(name)) return null;
        int ticks = user.getTicksUsingItem();
        int[] hold = HOLDS.get(user);
        if (hold == null || ticks < hold[1]) HOLDS.put(user, hold = new int[] {user.getRandom().nextInt(UkulelePose.HOLDS), ticks});
        hold[1] = ticks;
        UkuleleSong song = stack.getItemHolder().getData(TBDataMaps.UKULELE);
        return new UkulelePlaying(name, new UkulelePose(hold[0], firstPerson, ticks + partialTick, song == null ? DEFAULT_DELAY : song.noteDelay(),
                slim, user.getMainArm() == HumanoidArm.LEFT));
    }
}
