package com.thaumaturgicbases.compat.ironsartifice;

import com.thaumaturgicbases.ThaumaturgicBases;
import com.thaumaturgicbases.revolver.GunHooks.ShotMods;
import com.thaumaturgicbases.revolver.TBRevolver;
import io.redspace.irons_artifice.attribute.GunRangedAttribute;
import io.redspace.irons_artifice.data.ComponentType;
import io.redspace.irons_artifice.data.ShotComponentMap;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.Value;
import io.redspace.irons_artifice.gun.GunProfile;
import io.redspace.irons_artifice.gun.Guns;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.MagazineContents;
import io.redspace.irons_artifice.modifier.GunModifier;
import io.redspace.irons_artifice.modifier.ModifierItem;
import io.redspace.irons_artifice.modifier.OnHitEffect;
import io.redspace.irons_artifice.modifier.PostHitEffect;
import io.redspace.irons_artifice.modifier.on_hit_handlers.FreezePostHit;
import io.redspace.irons_artifice.modifier.on_hit_handlers.IgnitePostHit;
import io.redspace.irons_artifice.modifier.on_hit_handlers.PoisonPostHit;
import io.redspace.irons_artifice.modifier.on_hit_handlers.VenomOnHit;
import io.redspace.irons_artifice.registry.IronsArtificeAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * The one place Iron's Arms 'n' Artifice numbers become ours. A probe copy of the matching IAA gun's base shot (the
 * Blackpowder Revolver for the revolver, the Musket for the musket) gets every fitted modifier applied, then the
 * shooter's IAA attributes; what changed between the untouched copy and the probe is read off one stat per line.
 * Damage and bullet speed are kept as ratios, so our own frame numbers stay in charge; piercing, projectile count,
 * spread and knockback are added as they changed. Fire, freezing and poison are read from the probe's hit effects.
 * A modifier that does anything else (ricochet, seeking, leech, souls, chain lightning, other mob effects, fire rate,
 * reloading and the like) is not supported as a whole: it cannot be fitted and is left out of the shot.
 */
public final class IaaShotMapping {
    private IaaShotMapping() {
    }

    /** The IAA gun whose base shot stands for ours. */
    static GunProfile reference(ItemStack gun) {
        return gun.is(TBRevolver.MUSKET.get()) ? Guns.MUSKET : Guns.BLACKPOWDER_REVOLVER;
    }

    /** The changes {@code gun}'s fitted modifiers and {@code shooter}'s IAA attributes make to its shot. */
    public static ShotMods map(ItemStack gun, Entity shooter) {
        List<GunModifier> mods = new ArrayList<>();
        for (Item item : IaaGunParts.fitted(gun)) if (fits(item)) mods.add(((ModifierItem) item).getModifier());
        return map(gun, reference(gun), mods, shooter instanceof LivingEntity living ? living : null);
    }

    static ShotMods map(ItemStack gun, GunProfile ref, List<GunModifier> mods, LivingEntity shooter) {
        ShotComponentMap before = ref.baseProfile().deepCopy();
        ShotComponentMap probe = before.deepCopy();
        for (GunModifier m : mods) m.apply(probe);
        if (shooter != null) {
            ShotProfile shot = new ShotProfile(gun, ref, MagazineContents.EMPTY, probe);
            // The shooter's own IAA stats, 26.1.2 only: one line per stat we carry.
            attribute(shooter, IronsArtificeAttributes.DAMAGE, shot);
            attribute(shooter, IronsArtificeAttributes.BULLET_SPEED, shot);
            attribute(shooter, IronsArtificeAttributes.PIERCING, shot);
            attribute(shooter, IronsArtificeAttributes.KNOCKBACK, shot);
            attribute(shooter, IronsArtificeAttributes.SPREAD, shot);
            attribute(shooter, IronsArtificeAttributes.PROJECTILE_COUNT, shot);
        }
        return read(before, probe);
    }

    private static void attribute(LivingEntity shooter, DeferredHolder<Attribute, GunRangedAttribute> holder, ShotProfile shot) {
        AttributeInstance instance = shooter.getAttribute(holder);
        if (instance != null) holder.get().applyTo(instance, shot);
    }

    /** What changed from {@code before} to {@code after}, one stat per line. */
    static ShotMods read(ShotComponentMap before, ShotComponentMap after) {
        float damage = ratio(before, after, ShotComponents.DAMAGE);
        float speed = ratio(before, after, ShotComponents.BULLET_SPEED);
        int pierce = (int) Math.round(delta(before, after, ShotComponents.PIERCING));
        float knockback = (float) delta(before, after, ShotComponents.KNOCKBACK);
        float spread = (float) delta(before, after, ShotComponents.SPREAD);
        int extra = (int) Math.round(delta(before, after, ShotComponents.PROJECTILE_COUNT));
        int fire = fireTicks(after) - fireTicks(before);
        int freeze = freezeTicks(after) - freezeTicks(before);
        int[] poison = poison(after);
        int[] poisonBefore = poison(before);
        int poisonTicks = poison[0] - poisonBefore[0];
        return new ShotMods(damage, speed, Math.max(0, pierce), Math.max(0.0F, knockback), spread, Math.max(0, extra),
                Math.max(0, fire), Math.max(0, freeze), Math.max(0, poisonTicks), poisonTicks > 0 ? poison[1] : 0);
    }

    private static double value(ShotComponentMap map, ComponentType<Value> type) {
        return map.has(type) ? map.getOrDefault(type).compute() : type.provideDefaultValue().compute();
    }

    private static float ratio(ShotComponentMap before, ShotComponentMap after, ComponentType<Value> type) {
        double b = value(before, type);
        return b > 1.0E-6 ? (float) (value(after, type) / b) : 1.0F;
    }

    private static double delta(ShotComponentMap before, ShotComponentMap after, ComponentType<Value> type) {
        return value(after, type) - value(before, type);
    }

    private static int fireTicks(ShotComponentMap map) {
        if (!map.has(ShotComponents.POST_HIT_EFFECTS)) return 0;
        int ticks = 0;
        for (PostHitEffect e : map.getOrDefault(ShotComponents.POST_HIT_EFFECTS).all())
            if (e instanceof IgnitePostHit ignite) ticks += ignite.getDurationTicks();
        return ticks;
    }

    private static int freezeTicks(ShotComponentMap map) {
        if (!map.has(ShotComponents.POST_HIT_EFFECTS)) return 0;
        int ticks = 0;
        for (PostHitEffect e : map.getOrDefault(ShotComponents.POST_HIT_EFFECTS).all())
            if (e instanceof FreezePostHit) ticks += FreezePostHit.FREEZE_TICKS;
        return ticks;
    }

    /** Poison ticks and the highest amplifier, from IAA's poison and venom effects. */
    private static int[] poison(ShotComponentMap map) {
        int ticks = 0;
        int amp = 0;
        if (map.has(ShotComponents.POST_HIT_EFFECTS)) for (PostHitEffect e : map.getOrDefault(ShotComponents.POST_HIT_EFFECTS).all())
            if (e instanceof PoisonPostHit p) {
                ticks += p.getDurationTicks();
                amp = Math.max(amp, p.getAmplifier());
            }
        if (map.has(ShotComponents.ON_HIT)) for (OnHitEffect e : map.getOrDefault(ShotComponents.ON_HIT).all())
            if (e instanceof VenomOnHit v) {
                ticks += v.getDurationTicks();
                amp = Math.max(amp, v.getAmplifier());
            }
        return new int[]{ticks, amp};
    }

    /** Modifiers our guns may take: listed in this tag, which packs can change, and fully supported. */
    public static final TagKey<Item> FITTABLE = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(ThaumaturgicBases.MODID, "gun_modifiers"));

    /** Stats we carry onto our shot. */
    private static final List<ComponentType<Value>> CARRIED = List.of(ShotComponents.DAMAGE, ShotComponents.BULLET_SPEED,
            ShotComponents.PIERCING, ShotComponents.KNOCKBACK, ShotComponents.SPREAD, ShotComponents.PROJECTILE_COUNT);
    /** Stats our guns have no use for; a modifier that moves one is not supported. */
    private static final List<ComponentType<Value>> NOT_CARRIED = List.of(ShotComponents.IN_AIR_PENALTY,
            ShotComponents.FIRE_DELAY, ShotComponents.FIRE_RATE, ShotComponents.AMMO_CONSUME_CHANCE, ShotComponents.ACCELERATING,
            ShotComponents.GRAVITY, ShotComponents.BULLET_DRAG, ShotComponents.UNDERWATER_DRAG,
            ShotComponents.BLOCK_DAMAGE_MULTIPLIER, ShotComponents.RELOAD_SPEED_MULTIPLIER, ShotComponents.RICOCHET,
            ShotComponents.SEEKING, ShotComponents.LEECH, ShotComponents.SOUL_CHANCE, ShotComponents.SOUL_DAMAGE,
            ShotComponents.CHARACTER_BLOWBACK);
    private static final List<Class<?>> CARRIED_EFFECTS = List.of(IgnitePostHit.class, FreezePostHit.class,
            PoisonPostHit.class, VenomOnHit.class);
    private static final Map<Item, String> WHY_NOT = new ConcurrentHashMap<>();

    /** True when {@code item} is an IAA modifier our guns can take. */
    public static boolean fits(Item item) {
        return item instanceof ModifierItem && item.builtInRegistryHolder().is(FITTABLE) && whyNot(item).isEmpty();
    }

    /** Empty when everything {@code item} does is carried onto our shot, else what is not. */
    public static String whyNot(Item item) {
        if (!(item instanceof ModifierItem m)) return "not an IAA modifier";
        return WHY_NOT.computeIfAbsent(item, i -> unsupported(m.getModifier()));
    }

    static String unsupported(GunModifier modifier) {
        if (modifier.getPatch().isPresent()) return "changes the gun item";
        boolean any = false;
        for (GunProfile ref : List.of(Guns.BLACKPOWDER_REVOLVER, Guns.MUSKET)) {
            ShotComponentMap before = ref.baseProfile().deepCopy();
            ShotComponentMap after = before.deepCopy();
            modifier.apply(after);
            for (ComponentType<Value> t : NOT_CARRIED)
                if (Math.abs(delta(before, after, t)) > 1.0E-6) return t.getName().getPath();
            for (ComponentType<Boolean> t : List.of(ShotComponents.FORCE_AUTO_FIRE, ShotComponents.BREAKS_BLOCKS))
                if (flag(before, t) != flag(after, t)) return t.getName().getPath();
            if (after.has(ShotComponents.SOUL_TOKEN) && !before.has(ShotComponents.SOUL_TOKEN)) return "soul_token";
            String effect = newEffect(effects(before), effects(after));
            if (effect != null) return effect;
            for (ComponentType<Value> t : CARRIED) if (Math.abs(delta(before, after, t)) > 1.0E-6) any = true;
            if (!effects(after).equals(effects(before))) any = true;
        }
        return any ? "" : "changes nothing our guns use";
    }

    private static boolean flag(ShotComponentMap map, ComponentType<Boolean> type) {
        return Boolean.TRUE.equals(map.has(type) ? map.getOrDefault(type) : type.provideDefaultValue());
    }

    /** How many of each on-shot, on-hit and after-hit effect class the shot has. */
    private static Map<Class<?>, Integer> effects(ShotComponentMap map) {
        Map<Class<?>, Integer> out = new HashMap<>();
        if (map.has(ShotComponents.ON_SHOT)) for (Object e : map.getOrDefault(ShotComponents.ON_SHOT).all()) out.merge(e.getClass(), 1, Integer::sum);
        if (map.has(ShotComponents.ON_HIT)) for (Object e : map.getOrDefault(ShotComponents.ON_HIT).all()) out.merge(e.getClass(), 1, Integer::sum);
        if (map.has(ShotComponents.POST_HIT_EFFECTS)) for (Object e : map.getOrDefault(ShotComponents.POST_HIT_EFFECTS).all()) out.merge(e.getClass(), 1, Integer::sum);
        return out;
    }

    private static String newEffect(Map<Class<?>, Integer> before, Map<Class<?>, Integer> after) {
        for (Map.Entry<Class<?>, Integer> e : after.entrySet())
            if (e.getValue() > before.getOrDefault(e.getKey(), 0) && !CARRIED_EFFECTS.contains(e.getKey())) return e.getKey().getSimpleName();
        return null;
    }

    /**
     * Checks the mapping against every IAA modifier item that is loaded, with no stand-ins: no modifiers maps to no change,
     * and each modifier that moves a carried stat on the probe moves the same stat, the same way, in the mapping.
     * Gives back one line per failure; empty means it passed. {@code checked[0]} gets the number of modifiers looked at.
     */
    public static List<String> selfTest(int[] checked) {
        return selfTest(checked, new ArrayList<>(), new ArrayList<>());
    }

    /**
     * As {@link #selfTest(int[])}, also filling {@code fit} with the modifiers our guns take and {@code refused} with
     * "id: reason" for the rest. A refused modifier must not fit; a listed one that is supported must be in the tag.
     */
    public static List<String> selfTest(int[] checked, List<String> fit, List<String> refused) {
        List<String> fails = new ArrayList<>();
        for (GunProfile ref : List.of(Guns.BLACKPOWDER_REVOLVER, Guns.MUSKET)) {
            ShotMods none = map(ItemStack.EMPTY, ref, List.of(), null);
            if (!none.equals(ShotMods.NONE)) fails.add("no modifiers on " + ref + " mapped to " + none);
        }
        int n = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            if (!(item instanceof ModifierItem m)) continue;
            n++;
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            String why = whyNot(item);
            if (!why.isEmpty()) {
                refused.add(id + ": " + why);
                if (fits(item)) fails.add(id + ": not supported (" + why + ") but fits");
                continue;
            }
            fit.add(id);
            if (!fits(item)) fails.add(id + ": supported but not in #" + FITTABLE.location());
            ShotComponentMap before = Guns.BLACKPOWDER_REVOLVER.baseProfile().deepCopy();
            ShotComponentMap after = before.deepCopy();
            m.getModifier().apply(after);
            ShotMods got = read(before, after);
            same(fails, id, "damage", sign(value(after, ShotComponents.DAMAGE) - value(before, ShotComponents.DAMAGE)), sign(got.damage() - 1.0));
            same(fails, id, "speed", sign(value(after, ShotComponents.BULLET_SPEED) - value(before, ShotComponents.BULLET_SPEED)), sign(got.speed() - 1.0));
            same(fails, id, "spread", sign(delta(before, after, ShotComponents.SPREAD)), sign(got.spread()));
            if (delta(before, after, ShotComponents.PIERCING) >= 0.5 && got.pierce() <= 0) fails.add(id + ": piercing rose but none carried");
            if (delta(before, after, ShotComponents.PROJECTILE_COUNT) >= 0.5 && got.extraShots() <= 0) fails.add(id + ": projectiles rose but none carried");
            if (delta(before, after, ShotComponents.KNOCKBACK) > 1.0E-6 && got.knockback() <= 0.0F) fails.add(id + ": knockback rose but none carried");
            if (fireTicks(after) > 0 && got.fireTicks() <= 0) fails.add(id + ": sets alight but no fire carried");
            if (freezeTicks(after) > 0 && got.freezeTicks() <= 0) fails.add(id + ": freezes but no freezing carried");
            if (poison(after)[0] > 0 && got.poisonTicks() <= 0) fails.add(id + ": poisons but no poison carried");
        }
        checked[0] = n;
        return fails;
    }

    private static int sign(double d) {
        return Math.abs(d) < 1.0E-6 ? 0 : d > 0 ? 1 : -1;
    }

    private static void same(List<String> fails, String id, String stat, int probe, int mapped) {
        if (probe != mapped) fails.add(id + ": " + stat + " moved " + probe + " on the probe but " + mapped + " in the mapping");
    }
}
