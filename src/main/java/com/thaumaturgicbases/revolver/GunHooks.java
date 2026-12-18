package com.thaumaturgicbases.revolver;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Where another mod's gun parts reach the revolver and musket. Nothing is installed by default, so a shot keeps its own
 * numbers ({@link ShotMods#NONE}) and a reload only uses the jars. A compat module installs one {@link Hooks} at startup.
 */
public final class GunHooks {
    /**
     * Changes to one shot. {@code damage} and {@code speed} multiply ours; {@code pierce} is how many more targets it goes
     * through; {@code knockback} is a vanilla knockback strength added on a hit; {@code spread} is the inaccuracy in
     * degrees; {@code extraShots} is how many more bullets one pull fires; the rest are ticks of fire, freezing and poison.
     */
    public record ShotMods(float damage, float speed, int pierce, float knockback, float spread, int extraShots,
                           int fireTicks, int freezeTicks, int poisonTicks, int poisonAmplifier) {
        public static final ShotMods NONE = new ShotMods(1.0F, 1.0F, 0, 0.0F, 0.0F, 0, 0, 0, 0, 0);
        public static final Codec<ShotMods> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("damage").forGetter(ShotMods::damage),
                Codec.FLOAT.fieldOf("speed").forGetter(ShotMods::speed),
                Codec.INT.fieldOf("pierce").forGetter(ShotMods::pierce),
                Codec.FLOAT.fieldOf("knockback").forGetter(ShotMods::knockback),
                Codec.FLOAT.fieldOf("spread").forGetter(ShotMods::spread),
                Codec.INT.fieldOf("extra_shots").forGetter(ShotMods::extraShots),
                Codec.INT.fieldOf("fire_ticks").forGetter(ShotMods::fireTicks),
                Codec.INT.fieldOf("freeze_ticks").forGetter(ShotMods::freezeTicks),
                Codec.INT.fieldOf("poison_ticks").forGetter(ShotMods::poisonTicks),
                Codec.INT.fieldOf("poison_amplifier").forGetter(ShotMods::poisonAmplifier)
        ).apply(i, ShotMods::new));
    }

    public interface Hooks {
        /** The changes {@code gun}'s fitted parts and {@code shooter}'s own stats make to its next shot. */
        ShotMods shotMods(ItemStack gun, Entity shooter);

        /** Takes up to {@code max} rounds of outside ammunition from {@code player} for an empty gun; gives back how many. */
        int takeAmmo(Player player, ItemStack gun, int max);
    }

    private static Hooks hooks;

    private GunHooks() {
    }

    public static void install(Hooks installed) {
        hooks = installed;
    }

    public static boolean installed() {
        return hooks != null;
    }

    public static ShotMods shotMods(ItemStack gun, Entity shooter) {
        return hooks == null || shooter == null ? ShotMods.NONE : hooks.shotMods(gun, shooter);
    }

    public static int takeAmmo(Player player, ItemStack gun, int max) {
        return hooks == null || max <= 0 ? 0 : hooks.takeAmmo(player, gun, max);
    }
}
