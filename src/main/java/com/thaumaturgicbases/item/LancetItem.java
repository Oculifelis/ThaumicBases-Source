package com.thaumaturgicbases.item;

import com.thaumaturgicbases.TBParticles;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.SimpleTier;

/** The Crimson Lancet: every third hit in a row on one target gives its holder half a heart. */
public class LancetItem extends SwordItem {
    private static final int HITS = 3;
    private static final float HEAL = 1.0F;
    /** The diamond tier with the lancet's uses. */
    private static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1200, Tiers.DIAMOND.getSpeed(), Tiers.DIAMOND.getAttackDamageBonus(),
            Tiers.DIAMOND.getEnchantmentValue(), Tiers.DIAMOND::getRepairIngredient);

    private record Streak(int target, int hits) {
    }

    private static final Map<LivingEntity, Streak> STREAKS = new WeakHashMap<>();

    public LancetItem(Properties props) {
        super(TIER, props);
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        super.postHurtEnemy(stack, target, attacker);
        if (target.level() instanceof ServerLevel level) strike(level, target, attacker);
    }

    /** Counts one landed hit, heals on the third, and shows both. */
    public static void strike(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        Streak last = STREAKS.get(attacker);
        int hits = last != null && last.target == target.getId() ? last.hits + 1 : 1;
        Vec3 wound = target.position().add(0, target.getBbHeight() * 0.65, 0);
        Vec3 side = attacker.position().add(0, attacker.getBbHeight() * 0.65, 0).subtract(wound);
        if (side.lengthSqr() > 1.0E-4) wound = wound.add(side.normalize().scale(target.getBbWidth() * 0.5 + 0.1));
        RandomSource r = level.getRandom();
        send(level, TBParticles.BLOOD_BURST.get(), wound, Vec3.ZERO);
        for (int i = 0; i < 12; i++) {
            double a = i / 12.0 * Math.PI * 2 + r.nextDouble() * 0.4, v = 0.12 + r.nextDouble() * 0.14;
            send(level, TBParticles.BLOOD_FLECK.get(), wound, new Vec3(Math.cos(a) * v, 0.06 + r.nextDouble() * 0.18, Math.sin(a) * v));
        }
        if (hits < HITS) {
            STREAKS.put(attacker, new Streak(target.getId(), hits));
            return;
        }
        STREAKS.remove(attacker);
        attacker.heal(HEAL);
        Vec3 chest = attacker.position().add(0, attacker.getBbHeight() * 0.6, 0);
        Vec3 path = chest.subtract(wound);
        for (int i = 0; i < 14; i++) send(level, TBParticles.BLOOD_RETURN.get(), wound, path);
        send(level, TBParticles.HEART_WISP.get(), chest.add(0, attacker.getBbHeight() * 0.35, 0), Vec3.ZERO);
    }

    /** One particle that gets {@code v} as its speed unchanged. */
    private static void send(ServerLevel level, ParticleOptions type, Vec3 at, Vec3 v) {
        level.sendParticles(type, at.x, at.y, at.z, 0, v.x, v.y, v.z, 1);
    }
}
